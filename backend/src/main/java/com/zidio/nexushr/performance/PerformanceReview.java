package com.zidio.nexushr.performance;

import com.zidio.nexushr.common.BaseEntity;
import com.zidio.nexushr.employee.Employee;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "performance_reviews")
public class PerformanceReview extends BaseEntity {

    public enum Status { DRAFT, SUBMITTED, ACKNOWLEDGED }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id")
    private Employee employee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reviewer_id")
    private Employee reviewer;

    /** Review cycle label, e.g. "2026-H1". */
    @Column(nullable = false, length = 20)
    private String cycle;

    /** 1-5 ratings per competency. */
    @Column(name = "rating_technical", nullable = false)
    private int ratingTechnical;

    @Column(name = "rating_communication", nullable = false)
    private int ratingCommunication;

    @Column(name = "rating_teamwork", nullable = false)
    private int ratingTeamwork;

    @Column(name = "rating_ownership", nullable = false)
    private int ratingOwnership;

    @Column(name = "overall_rating", nullable = false, precision = 3, scale = 2)
    private BigDecimal overallRating;

    @Column(length = 1000)
    private String strengths;

    @Column(length = 1000)
    private String improvements;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.SUBMITTED;
}
