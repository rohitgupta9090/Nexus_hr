package com.zidio.nexushr.leave;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {

    List<LeaveRequest> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);

    List<LeaveRequest> findByStatusOrderByCreatedAtDesc(LeaveRequest.Status status);

    @Query("""
            SELECT lr FROM LeaveRequest lr JOIN FETCH lr.employee e
            WHERE e.manager.id = :managerId AND lr.status = 'PENDING'
            ORDER BY lr.createdAt
            """)
    List<LeaveRequest> findPendingForManager(@Param("managerId") Long managerId);

    long countByEmployeeIdAndStatusAndCreatedAtAfter(Long employeeId, LeaveRequest.Status status, Instant after);

    long countByStatus(LeaveRequest.Status status);
}
