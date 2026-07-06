package com.zidio.nexushr.payroll;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PayrollRunRepository extends JpaRepository<PayrollRun, Long> {
    Optional<PayrollRun> findByYearAndMonth(int year, int month);
    List<PayrollRun> findAllByOrderByYearDescMonthDesc();
}
