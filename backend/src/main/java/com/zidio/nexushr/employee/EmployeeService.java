package com.zidio.nexushr.employee;

import com.zidio.nexushr.audit.AuditService;
import com.zidio.nexushr.common.BadRequestException;
import com.zidio.nexushr.common.NotFoundException;
import com.zidio.nexushr.notification.NotificationService;
import com.zidio.nexushr.payroll.SalaryStructure;
import com.zidio.nexushr.payroll.SalaryStructureRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EmployeeService {

    private static final String PASSWORD_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789@#$";

    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;
    private final SalaryStructureRepository salaryStructureRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final NotificationService notificationService;
    private final SecureRandom random = new SecureRandom();

    public Page<EmployeeDtos.EmployeeResponse> search(String q, Long departmentId, EmployeeStatus status,
                                                      int page, int size) {
        String query = (q == null || q.isBlank()) ? null : q.trim();
        return employeeRepository.search(query, departmentId, status,
                        PageRequest.of(page, Math.min(size, 100), Sort.by("firstName")))
                .map(EmployeeDtos.EmployeeResponse::from);
    }

    public Employee getById(Long id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Employee not found: " + id));
    }

    public List<EmployeeDtos.EmployeeResponse> getTeam(Employee manager) {
        return employeeRepository.findByManagerId(manager.getId()).stream()
                .map(EmployeeDtos.EmployeeResponse::from).toList();
    }

    @Transactional
    public EmployeeDtos.OnboardResponse onboard(EmployeeDtos.CreateEmployeeRequest request, Employee actor) {
        if (employeeRepository.existsByEmail(request.email())) {
            throw new BadRequestException("An employee with this email already exists");
        }
        Department department = departmentRepository.findById(request.departmentId())
                .orElseThrow(() -> new NotFoundException("Department not found"));

        Employee employee = new Employee();
        employee.setEmployeeCode(nextEmployeeCode());
        employee.setFirstName(request.firstName());
        employee.setLastName(request.lastName());
        employee.setEmail(request.email());
        employee.setPhone(request.phone());
        employee.setRole(request.role());
        employee.setStatus(EmployeeStatus.ONBOARDING);
        employee.setDepartment(department);
        employee.setDesignation(request.designation());
        employee.setJoiningDate(request.joiningDate());
        employee.setSkills(request.skills());
        if (request.managerId() != null) {
            employee.setManager(getById(request.managerId()));
        }

        String temporaryPassword = generatePassword();
        employee.setPassword(passwordEncoder.encode(temporaryPassword));
        employee = employeeRepository.save(employee);

        // Initial salary structure: 40% HRA, 20% allowances of basic
        SalaryStructure salary = new SalaryStructure();
        salary.setEmployee(employee);
        salary.setBasic(request.basicSalary());
        salary.setHra(request.basicSalary().multiply(new BigDecimal("0.40")));
        salary.setAllowances(request.basicSalary().multiply(new BigDecimal("0.20")));
        salary.setEffectiveFrom(request.joiningDate());
        salaryStructureRepository.save(salary);

        auditService.log(actor, "EMPLOYEE_ONBOARD",
                "Onboarded " + employee.getFullName() + " (" + employee.getEmployeeCode() + ")");
        if (employee.getManager() != null) {
            notificationService.notify(employee.getManager(), "New team member",
                    employee.getFullName() + " has joined your team as " + employee.getDesignation(), "TEAM");
        }
        return new EmployeeDtos.OnboardResponse(EmployeeDtos.EmployeeResponse.from(employee), temporaryPassword);
    }

    @Transactional
    public EmployeeDtos.EmployeeResponse update(Long id, EmployeeDtos.UpdateEmployeeRequest request, Employee actor) {
        Employee employee = getById(id);
        if (request.firstName() != null) employee.setFirstName(request.firstName());
        if (request.lastName() != null) employee.setLastName(request.lastName());
        if (request.phone() != null) employee.setPhone(request.phone());
        if (request.role() != null) employee.setRole(request.role());
        if (request.designation() != null) employee.setDesignation(request.designation());
        if (request.skills() != null) employee.setSkills(request.skills());
        if (request.status() != null) employee.setStatus(request.status());
        if (request.departmentId() != null) {
            employee.setDepartment(departmentRepository.findById(request.departmentId())
                    .orElseThrow(() -> new NotFoundException("Department not found")));
        }
        if (request.managerId() != null) {
            if (request.managerId().equals(id)) {
                throw new BadRequestException("An employee cannot be their own manager");
            }
            employee.setManager(getById(request.managerId()));
        }
        auditService.log(actor, "EMPLOYEE_UPDATE", "Updated profile of " + employee.getFullName());
        return EmployeeDtos.EmployeeResponse.from(employeeRepository.save(employee));
    }

    @Transactional
    public EmployeeDtos.EmployeeResponse activate(Long id, Employee actor) {
        Employee employee = getById(id);
        employee.setStatus(EmployeeStatus.ACTIVE);
        auditService.log(actor, "EMPLOYEE_ACTIVATE", "Activated " + employee.getFullName());
        return EmployeeDtos.EmployeeResponse.from(employeeRepository.save(employee));
    }

    @Transactional
    public EmployeeDtos.EmployeeResponse offboard(Long id, Employee actor) {
        Employee employee = getById(id);
        employee.setStatus(EmployeeStatus.OFFBOARDED);
        employee.setExitDate(LocalDate.now());
        auditService.log(actor, "EMPLOYEE_OFFBOARD",
                "Offboarded " + employee.getFullName() + " (" + employee.getEmployeeCode() + ")");
        return EmployeeDtos.EmployeeResponse.from(employeeRepository.save(employee));
    }

    private String nextEmployeeCode() {
        long count = employeeRepository.count() + 1;
        return String.format("NX%05d", count);
    }

    private String generatePassword() {
        StringBuilder sb = new StringBuilder("Nx@");
        for (int i = 0; i < 9; i++) {
            sb.append(PASSWORD_CHARS.charAt(random.nextInt(PASSWORD_CHARS.length())));
        }
        return sb.toString();
    }
}
