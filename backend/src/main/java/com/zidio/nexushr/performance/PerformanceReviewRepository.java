package com.zidio.nexushr.performance;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PerformanceReviewRepository extends JpaRepository<PerformanceReview, Long> {
    List<PerformanceReview> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);
    Optional<PerformanceReview> findFirstByEmployeeIdOrderByCreatedAtDesc(Long employeeId);
}
