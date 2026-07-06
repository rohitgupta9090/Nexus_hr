package com.zidio.nexushr.leave;

import com.zidio.nexushr.audit.AuditService;
import com.zidio.nexushr.common.BadRequestException;
import com.zidio.nexushr.common.NotFoundException;
import com.zidio.nexushr.employee.Employee;
import com.zidio.nexushr.employee.EmployeeRepository;
import com.zidio.nexushr.employee.Role;
import com.zidio.nexushr.notification.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LeaveService {

    private final LeaveRequestRepository leaveRequestRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final EmployeeRepository employeeRepository;
    private final NotificationService notificationService;
    private final AuditService auditService;

    @Transactional
    public LeaveRequest apply(Employee principal, LeaveRequest.Type type, LocalDate startDate,
                              LocalDate endDate, String reason) {
        // Re-load inside the transaction: the security principal's lazy relations
        // (manager) belong to the auth filter's already-closed session.
        Employee employee = employeeRepository.findById(principal.getId())
                .orElseThrow(() -> new NotFoundException("Employee not found"));
        if (endDate.isBefore(startDate)) {
            throw new BadRequestException("End date cannot be before start date");
        }
        int workingDays = countWorkingDays(startDate, endDate);
        if (workingDays == 0) {
            throw new BadRequestException("The selected range contains no working days");
        }

        if (type != LeaveRequest.Type.UNPAID) {
            LeaveBalance balance = leaveBalanceRepository
                    .findByEmployeeIdAndYearAndType(employee.getId(), startDate.getYear(), type)
                    .orElseThrow(() -> new BadRequestException("No " + type + " leave balance found for you"));
            if (balance.remaining() < workingDays) {
                throw new BadRequestException("Insufficient " + type + " balance: " + balance.remaining()
                        + " day(s) remaining, " + workingDays + " requested");
            }
        }

        LeaveRequest request = new LeaveRequest();
        request.setEmployee(employee);
        request.setType(type);
        request.setStartDate(startDate);
        request.setEndDate(endDate);
        request.setDays(workingDays);
        request.setReason(reason);
        request = leaveRequestRepository.save(request);

        if (employee.getManager() != null) {
            notificationService.notify(employee.getManager(), "Leave approval needed",
                    employee.getFullName() + " requested " + workingDays + " day(s) of "
                            + type.name().toLowerCase() + " leave (" + startDate + " to " + endDate + ")",
                    "LEAVE");
        }
        return request;
    }

    @Transactional
    public LeaveRequest decide(Long requestId, Employee approver, boolean approve, String note) {
        LeaveRequest request = leaveRequestRepository.findById(requestId)
                .orElseThrow(() -> new NotFoundException("Leave request not found"));
        if (request.getStatus() != LeaveRequest.Status.PENDING) {
            throw new BadRequestException("This request has already been " + request.getStatus().name().toLowerCase());
        }
        boolean isOwnManager = request.getEmployee().getManager() != null
                && request.getEmployee().getManager().getId().equals(approver.getId());
        boolean isHrOrAdmin = approver.getRole() == Role.HR || approver.getRole() == Role.ADMIN;
        if (!isOwnManager && !isHrOrAdmin) {
            throw new BadRequestException("Only the employee's manager or HR can decide this request");
        }

        request.setStatus(approve ? LeaveRequest.Status.APPROVED : LeaveRequest.Status.REJECTED);
        request.setApprover(approver);
        request.setDecisionNote(note);
        request.setDecidedAt(Instant.now());

        if (approve && request.getType() != LeaveRequest.Type.UNPAID) {
            LeaveBalance balance = leaveBalanceRepository
                    .findByEmployeeIdAndYearAndType(request.getEmployee().getId(),
                            request.getStartDate().getYear(), request.getType())
                    .orElseThrow(() -> new BadRequestException("Leave balance not found"));
            balance.setUsed(balance.getUsed() + request.getDays());
            leaveBalanceRepository.save(balance);
        }

        notificationService.notify(request.getEmployee(),
                "Leave " + (approve ? "approved" : "rejected"),
                "Your " + request.getType().name().toLowerCase() + " leave (" + request.getStartDate()
                        + " to " + request.getEndDate() + ") was " + (approve ? "approved" : "rejected")
                        + " by " + approver.getFullName(),
                "LEAVE");
        auditService.log(approver, approve ? "LEAVE_APPROVE" : "LEAVE_REJECT",
                "Leave request #" + request.getId() + " of " + request.getEmployee().getFullName());
        return leaveRequestRepository.save(request);
    }

    @Transactional
    public LeaveRequest cancel(Long requestId, Employee employee) {
        LeaveRequest request = leaveRequestRepository.findById(requestId)
                .orElseThrow(() -> new NotFoundException("Leave request not found"));
        if (!request.getEmployee().getId().equals(employee.getId())) {
            throw new BadRequestException("You can only cancel your own leave requests");
        }
        if (request.getStatus() != LeaveRequest.Status.PENDING) {
            throw new BadRequestException("Only pending requests can be cancelled");
        }
        request.setStatus(LeaveRequest.Status.CANCELLED);
        return leaveRequestRepository.save(request);
    }

    public List<LeaveBalance> balances(Employee employee) {
        return leaveBalanceRepository.findByEmployeeIdAndYear(employee.getId(), LocalDate.now().getYear());
    }

    static int countWorkingDays(LocalDate start, LocalDate end) {
        return (int) start.datesUntil(end.plusDays(1))
                .filter(d -> d.getDayOfWeek().getValue() <= 5)
                .count();
    }
}
