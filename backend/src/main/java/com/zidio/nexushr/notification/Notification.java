package com.zidio.nexushr.notification;

import com.zidio.nexushr.common.BaseEntity;
import com.zidio.nexushr.employee.Employee;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "notifications")
public class Notification extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id")
    private Employee recipient;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, length = 600)
    private String message;

    /** Category tag: LEAVE, PAYROLL, PERFORMANCE, TEAM, SYSTEM ... */
    @Column(nullable = false, length = 30)
    private String type;

    @Column(name = "is_read", nullable = false)
    private boolean read = false;
}
