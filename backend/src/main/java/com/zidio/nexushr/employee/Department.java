package com.zidio.nexushr.employee;

import com.zidio.nexushr.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "departments")
public class Department extends BaseEntity {

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 10)
    private String code;

    @Column(length = 500)
    private String description;

    /** Comma-separated list of skills this department expects, used by AI skill-gap analysis. */
    @Column(name = "required_skills", length = 500)
    private String requiredSkills;

    public Department(String name, String code, String description, String requiredSkills) {
        this.name = name;
        this.code = code;
        this.description = description;
        this.requiredSkills = requiredSkills;
    }
}
