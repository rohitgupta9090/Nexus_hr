package com.zidio.nexushr.attendance;

import com.zidio.nexushr.employee.Employee;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/attendance")
@RequiredArgsConstructor
public class AttendanceController {

    private final AttendanceRepository attendanceRepository;
    private final AttendanceService attendanceService;

    @PostMapping("/check-in")
    public Map<String, Object> checkIn(@AuthenticationPrincipal Employee me,
                                       @RequestParam(defaultValue = "false") boolean wfh) {
        return toDto(attendanceService.checkIn(me, wfh));
    }

    @PostMapping("/check-out")
    public Map<String, Object> checkOut(@AuthenticationPrincipal Employee me) {
        return toDto(attendanceService.checkOut(me));
    }

    @GetMapping("/today")
    public Map<String, Object> today(@AuthenticationPrincipal Employee me) {
        Attendance a = attendanceService.today(me);
        return a == null ? Map.of("checkedIn", false) : toDto(a);
    }

    @GetMapping("/me")
    public List<Map<String, Object>> myHistory(@AuthenticationPrincipal Employee me,
                                               @RequestParam(defaultValue = "30") int days) {
        return attendanceService.history(me.getId(), LocalDate.now().minusDays(days), LocalDate.now())
                .stream().map(this::toDto).toList();
    }

    @GetMapping("/employee/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'MANAGER')")
    public List<Map<String, Object>> employeeHistory(@PathVariable Long id,
                                                     @RequestParam(defaultValue = "30") int days) {
        return attendanceService.history(id, LocalDate.now().minusDays(days), LocalDate.now())
                .stream().map(this::toDto).toList();
    }

    @GetMapping("/team")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'MANAGER')")
    public List<Map<String, Object>> teamToday(@AuthenticationPrincipal Employee me,
                                               @RequestParam(required = false)
                                               @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate target = date != null ? date : LocalDate.now();
        return attendanceRepository.findTeamAttendance(me.getId(), target).stream()
                .map(this::toDtoWithEmployee).toList();
    }

    @GetMapping("/all")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR')")
    public List<Map<String, Object>> allToday(@RequestParam(required = false)
                                              @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate target = date != null ? date : LocalDate.now();
        return attendanceRepository.findByWorkDate(target).stream()
                .map(this::toDtoWithEmployee).toList();
    }

    private Map<String, Object> toDto(Attendance a) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", a.getId());
        m.put("checkedIn", true);
        m.put("workDate", a.getWorkDate());
        m.put("checkIn", a.getCheckIn());
        m.put("checkOut", a.getCheckOut());
        m.put("status", a.getStatus().name());
        m.put("workHours", a.getWorkHours());
        return m;
    }

    private Map<String, Object> toDtoWithEmployee(Attendance a) {
        Map<String, Object> m = toDto(a);
        m.put("employeeId", a.getEmployee().getId());
        m.put("employeeName", a.getEmployee().getFullName());
        m.put("employeeCode", a.getEmployee().getEmployeeCode());
        return m;
    }
}
