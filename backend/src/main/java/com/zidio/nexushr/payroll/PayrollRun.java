package com.zidio.nexushr.payroll;

import com.zidio.nexushr.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "payroll_runs", uniqueConstraints = @UniqueConstraint(columnNames = {"pay_year", "pay_month"}))
public class PayrollRun extends BaseEntity {

    public enum Status { DRAFT, PROCESSED, PAID }

    @Column(name = "pay_year", nullable = false)
    private int year;

    /** 1-12 */
    @Column(name = "pay_month", nullable = false)
    private int month;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.DRAFT;

    @Column(name = "processed_at")
    private Instant processedAt;

    @Column(name = "employee_count")
    private int employeeCount;

    @Column(name = "total_gross", precision = 14, scale = 2)
    private BigDecimal totalGross = BigDecimal.ZERO;

    @Column(name = "total_net", precision = 14, scale = 2)
    private BigDecimal totalNet = BigDecimal.ZERO;
}
