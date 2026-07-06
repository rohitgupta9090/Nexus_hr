package com.zidio.nexushr.leave;

import com.zidio.nexushr.employee.Employee;
import com.zidio.nexushr.employee.Role;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/leaves")
@RequiredArgsConstructor
public class LeaveController {

    private final LeaveService leaveService;
    private final LeaveRequestRepository leaveRequestRepository;

    public record ApplyRequest(@NotNull LeaveRequest.Type type,
                               @NotNull LocalDate startDate,
                               @NotNull LocalDate endDate,
                               String reason) {}

    public record DecisionRequest(String note) {}

    @PostMapping
    public Map<String, Object> apply(@AuthenticationPrincipal Employee me,
                                     @Valid @RequestBody ApplyRequest request) {
        return toDto(leaveService.apply(me, request.type(), request.startDate(), request.endDate(), request.reason()));
    }

    @GetMapping("/me")
    public List<Map<String, Object>> myLeaves(@AuthenticationPrincipal Employee me) {
        return leaveRequestRepository.findByEmployeeIdOrderByCreatedAtDesc(me.getId())
                .stream().map(this::toDto).toList();
    }

    @GetMapping("/balances")
    public List<Map<String, Object>> myBalances(@AuthenticationPrincipal Employee me) {
        return leaveService.balances(me).stream()
                .map(b -> Map.<String, Object>of(
                        "type", b.getType().name(),
                        "allocated", b.getAllocated(),
                        "used", b.getUsed(),
                        "remaining", b.remaining()))
                .toList();
    }

    @GetMapping("/pending")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'MANAGER')")
    public List<Map<String, Object>> pending(@AuthenticationPrincipal Employee me) {
        List<LeaveRequest> requests = (me.getRole() == Role.HR || me.getRole() == Role.ADMIN)
                ? leaveRequestRepository.findByStatusOrderByCreatedAtDesc(LeaveRequest.Status.PENDING)
                : leaveRequestRepository.findPendingForManager(me.getId());
        return requests.stream().map(this::toDtoWithEmployee).toList();
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'MANAGER')")
    public Map<String, Object> approve(@PathVariable Long id, @AuthenticationPrincipal Employee me,
                                       @RequestBody(required = false) DecisionRequest request) {
        return toDto(leaveService.decide(id, me, true, request != null ? request.note() : null));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'MANAGER')")
    public Map<String, Object> reject(@PathVariable Long id, @AuthenticationPrincipal Employee me,
                                      @RequestBody(required = false) DecisionRequest request) {
        return toDto(leaveService.decide(id, me, false, request != null ? request.note() : null));
    }

    @PostMapping("/{id}/cancel")
    public Map<String, Object> cancel(@PathVariable Long id, @AuthenticationPrincipal Employee me) {
        return toDto(leaveService.cancel(id, me));
    }

    private Map<String, Object> toDto(LeaveRequest lr) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", lr.getId());
        m.put("type", lr.getType().name());
        m.put("startDate", lr.getStartDate());
        m.put("endDate", lr.getEndDate());
        m.put("days", lr.getDays());
        m.put("reason", lr.getReason());
        m.put("status", lr.getStatus().name());
        m.put("decisionNote", lr.getDecisionNote());
        m.put("approverName", lr.getApprover() != null ? lr.getApprover().getFullName() : null);
        m.put("createdAt", lr.getCreatedAt());
        return m;
    }

    private Map<String, Object> toDtoWithEmployee(LeaveRequest lr) {
        Map<String, Object> m = toDto(lr);
        m.put("employeeId", lr.getEmployee().getId());
        m.put("employeeName", lr.getEmployee().getFullName());
        m.put("employeeCode", lr.getEmployee().getEmployeeCode());
        return m;
    }
}
