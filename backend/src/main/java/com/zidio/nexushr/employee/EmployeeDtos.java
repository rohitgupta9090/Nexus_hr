package com.zidio.nexushr.employee;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

public class EmployeeDtos {

    public record CreateEmployeeRequest(
            @NotBlank String firstName,
            @NotBlank String lastName,
            @NotBlank @Email String email,
            String phone,
            @NotNull Role role,
            @NotNull Long departmentId,
            Long managerId,
            @NotBlank String designation,
            @NotNull LocalDate joiningDate,
            String skills,
            @NotNull BigDecimal basicSalary) {}

    public record UpdateEmployeeRequest(
            String firstName,
            String lastName,
            String phone,
            Role role,
            Long departmentId,
            Long managerId,
            String designation,
            String skills,
            EmployeeStatus status) {}

    public record EmployeeResponse(
            Long id,
            String employeeCode,
            String firstName,
            String lastName,
            String email,
            String phone,
            String role,
            String status,
            Long departmentId,
            String departmentName,
            Long managerId,
            String managerName,
            String designation,
            LocalDate joiningDate,
            LocalDate exitDate,
            String skills) {

        public static EmployeeResponse from(Employee e) {
            return new EmployeeResponse(
                    e.getId(), e.getEmployeeCode(), e.getFirstName(), e.getLastName(),
                    e.getEmail(), e.getPhone(), e.getRole().name(), e.getStatus().name(),
                    e.getDepartment() != null ? e.getDepartment().getId() : null,
                    e.getDepartment() != null ? e.getDepartment().getName() : null,
                    e.getManager() != null ? e.getManager().getId() : null,
                    e.getManager() != null ? e.getManager().getFullName() : null,
                    e.getDesignation(), e.getJoiningDate(), e.getExitDate(), e.getSkills());
        }
    }

    public record OnboardResponse(EmployeeResponse employee, String temporaryPassword) {}
}
