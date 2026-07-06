package com.zidio.nexushr.attendance;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    Optional<Attendance> findByEmployeeIdAndWorkDate(Long employeeId, LocalDate workDate);

    List<Attendance> findByEmployeeIdAndWorkDateBetweenOrderByWorkDateDesc(Long employeeId, LocalDate from, LocalDate to);

    List<Attendance> findByWorkDate(LocalDate workDate);

    long countByEmployeeIdAndWorkDateBetweenAndStatusIn(Long employeeId, LocalDate from, LocalDate to,
                                                        List<Attendance.Status> statuses);

    @Query("""
            SELECT a FROM Attendance a JOIN FETCH a.employee e
            WHERE e.manager.id = :managerId AND a.workDate = :date
            """)
    List<Attendance> findTeamAttendance(@Param("managerId") Long managerId, @Param("date") LocalDate date);
}
