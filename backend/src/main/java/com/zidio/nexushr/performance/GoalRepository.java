package com.zidio.nexushr.performance;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GoalRepository extends JpaRepository<Goal, Long> {
    List<Goal> findByEmployeeIdOrderByDueDateAsc(Long employeeId);
}
