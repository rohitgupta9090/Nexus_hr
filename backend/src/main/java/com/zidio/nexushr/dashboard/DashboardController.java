package com.zidio.nexushr.dashboard;

import com.zidio.nexushr.attendance.Attendance;
import com.zidio.nexushr.attendance.AttendanceRepository;
import com.zidio.nexushr.attendance.AttendanceService;
import com.zidio.nexushr.employee.*;
import com.zidio.nexushr.leave.LeaveRequestRepository;
import com.zidio.nexushr.leave.LeaveBalanceRepository;
import com.zidio.nexushr.leave.LeaveRequest;
import com.zidio.nexushr.payroll.PayrollRunRepository;
import com.zidio.nexushr.payroll.PayslipRepository;
import com.zidio.nexushr.performance.GoalRepository;
import com.zidio.nexushr.performance.PerformanceReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;
    private final AttendanceRepository attendanceRepository;
    private final AttendanceService attendanceService;
    private final LeaveRequestRepository leaveRequestRepository;
    private final PayrollRunRepository payrollRunRepository;
    private final GoalRepository goalRepository;

    @GetMapping("/admin")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR')")
    public Map<String, Object> admin() {
        Map<String, Object> m = new HashMap<>();
        List<Employee> active = employeeRepository.findByStatusNot(EmployeeStatus.OFFBOARDED);
        m.put("headcount", active.size());
        m.put("onboarding", employeeRepository.countByStatus(EmployeeStatus.ONBOARDING));
        m.put("offboarded", employeeRepository.countByStatus(EmployeeStatus.OFFBOARDED));

        // Department distribution
        m.put("departments", departmentRepository.findAll().stream()
                .map(d -> Map.of("name", d.getName(),
                        "count", employeeRepository.countByDepartmentIdAndStatusNot(d.getId(), EmployeeStatus.OFFBOARDED)))
                .toList());

        // Today's attendance summary
        List<Attendance> today = attendanceRepository.findByWorkDate(LocalDate.now());
        m.put("attendanceToday", Map.of(
                "checkedIn", today.size(),
                "wfh", today.stream().filter(a -> a.getStatus() == Attendance.Status.WFH).count(),
                "late", today.stream().filter(a -> a.getStatus() == Attendance.Status.LATE).count(),
                "expected", active.size()));

        m.put("pendingLeaves", leaveRequestRepository.countByStatus(LeaveRequest.Status.PENDING));

        // Payroll trend (last runs)
        m.put("payrollTrend", payrollRunRepository.findAllByOrderByYearDescMonthDesc().stream()
                .limit(6)
                .map(r -> Map.of("label", r.getMonth() + "/" + r.getYear(),
                        "totalNet", r.getTotalNet(), "totalGross", r.getTotalGross(),
                        "status", r.getStatus().name()))
                .toList());
        return m;
    }

    @GetMapping("/manager")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'MANAGER')")
    public Map<String, Object> manager(@AuthenticationPrincipal Employee me) {
        Map<String, Object> m = new HashMap<>();
        List<Employee> team = employeeRepository.findByManagerId(me.getId());
        m.put("teamSize", team.size());
        m.put("teamAttendanceToday", attendanceRepository.findTeamAttendance(me.getId(), LocalDate.now()).size());
        m.put("pendingApprovals", leaveRequestRepository.findPendingForManager(me.getId()).size());
        m.put("team", team.stream().map(t -> Map.of(
                "id", t.getId(), "name", t.getFullName(),
                "designation", t.getDesignation() == null ? "" : t.getDesignation(),
                "attendanceRate", attendanceService.attendanceRate(t.getId(), 30))).toList());
        return m;
    }

    @GetMapping("/me")
    public Map<String, Object> me(@AuthenticationPrincipal Employee me) {
        Map<String, Object> m = new HashMap<>();
        m.put("attendanceRate", attendanceService.attendanceRate(me.getId(), 30));
        var goals = goalRepository.findByEmployeeIdOrderByDueDateAsc(me.getId());
        m.put("goalCount", goals.size());
        m.put("avgGoalProgress", goals.isEmpty() ? 0
                : Math.round(goals.stream().mapToInt(g -> g.getProgress()).average().orElse(0)));
        return m;
    }
}
