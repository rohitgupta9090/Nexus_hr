package com.zidio.nexushr.payroll;

import com.zidio.nexushr.common.BaseEntity;
import com.zidio.nexushr.employee.Employee;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "salary_structures")
public class SalaryStructure extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id")
    private Employee employee;

    /** Monthly basic salary. */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal basic;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal hra;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal allowances;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    public BigDecimal gross() {
        return basic.add(hra).add(allowances);
    }
}
