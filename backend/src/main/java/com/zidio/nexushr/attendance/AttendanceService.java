package com.zidio.nexushr.attendance;

import com.zidio.nexushr.common.BadRequestException;
import com.zidio.nexushr.employee.Employee;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AttendanceService {

    /** Check-ins after this time are marked LATE. */
    private static final LocalTime LATE_THRESHOLD = LocalTime.of(9, 30);

    private final AttendanceRepository attendanceRepository;

    @Transactional
    public Attendance checkIn(Employee employee, boolean workFromHome) {
        LocalDate today = LocalDate.now();
        attendanceRepository.findByEmployeeIdAndWorkDate(employee.getId(), today).ifPresent(a -> {
            throw new BadRequestException("You have already checked in today at " + a.getCheckIn());
        });
        Attendance attendance = new Attendance();
        attendance.setEmployee(employee);
        attendance.setWorkDate(today);
        LocalTime now = LocalTime.now().withNano(0);
        attendance.setCheckIn(now);
        if (workFromHome) {
            attendance.setStatus(Attendance.Status.WFH);
        } else {
            attendance.setStatus(now.isAfter(LATE_THRESHOLD) ? Attendance.Status.LATE : Attendance.Status.PRESENT);
        }
        return attendanceRepository.save(attendance);
    }

    @Transactional
    public Attendance checkOut(Employee employee) {
        LocalDate today = LocalDate.now();
        Attendance attendance = attendanceRepository.findByEmployeeIdAndWorkDate(employee.getId(), today)
                .orElseThrow(() -> new BadRequestException("You have not checked in today"));
        if (attendance.getCheckOut() != null) {
            throw new BadRequestException("You have already checked out today at " + attendance.getCheckOut());
        }
        LocalTime now = LocalTime.now().withNano(0);
        attendance.setCheckOut(now);
        double hours = Duration.between(attendance.getCheckIn(), now).toMinutes() / 60.0;
        attendance.setWorkHours(Math.round(hours * 100.0) / 100.0);
        if (hours < 4.5 && attendance.getStatus() != Attendance.Status.WFH) {
            attendance.setStatus(Attendance.Status.HALF_DAY);
        }
        return attendanceRepository.save(attendance);
    }

    public Attendance today(Employee employee) {
        return attendanceRepository.findByEmployeeIdAndWorkDate(employee.getId(), LocalDate.now()).orElse(null);
    }

    public List<Attendance> history(Long employeeId, LocalDate from, LocalDate to) {
        return attendanceRepository.findByEmployeeIdAndWorkDateBetweenOrderByWorkDateDesc(employeeId, from, to);
    }

    /** Attendance rate (% of working days present in some form) over the last N days. */
    public double attendanceRate(Long employeeId, int days) {
        LocalDate to = LocalDate.now();
        LocalDate from = to.minusDays(days);
        long workingDays = from.datesUntil(to.plusDays(1))
                .filter(d -> d.getDayOfWeek().getValue() <= 5)
                .count();
        if (workingDays == 0) return 100.0;
        long present = attendanceRepository.countByEmployeeIdAndWorkDateBetweenAndStatusIn(
                employeeId, from, to,
                List.of(Attendance.Status.PRESENT, Attendance.Status.LATE,
                        Attendance.Status.WFH, Attendance.Status.HALF_DAY, Attendance.Status.ON_LEAVE));
        return Math.min(100.0, Math.round(present * 10000.0 / workingDays) / 100.0);
    }
}
