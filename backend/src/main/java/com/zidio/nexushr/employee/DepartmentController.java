package com.zidio.nexushr.employee;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/departments")
@RequiredArgsConstructor
public class DepartmentController {

    private final DepartmentRepository departmentRepository;
    private final EmployeeRepository employeeRepository;

    @GetMapping
    public List<Map<String, Object>> list() {
        return departmentRepository.findAll().stream()
                .map(d -> Map.<String, Object>of(
                        "id", d.getId(),
                        "name", d.getName(),
                        "code", d.getCode(),
                        "description", d.getDescription() == null ? "" : d.getDescription(),
                        "requiredSkills", d.getRequiredSkills() == null ? "" : d.getRequiredSkills(),
                        "headcount", employeeRepository.countByDepartmentIdAndStatusNot(d.getId(), EmployeeStatus.OFFBOARDED)))
                .toList();
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'HR')")
    public Department create(@RequestBody Department department) {
        return departmentRepository.save(department);
    }
}
