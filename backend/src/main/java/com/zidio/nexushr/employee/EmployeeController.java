package com.zidio.nexushr.employee;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/employees")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService employeeService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'MANAGER')")
    public Page<EmployeeDtos.EmployeeResponse> search(@RequestParam(required = false) String q,
                                                      @RequestParam(required = false) Long departmentId,
                                                      @RequestParam(required = false) EmployeeStatus status,
                                                      @RequestParam(defaultValue = "0") int page,
                                                      @RequestParam(defaultValue = "20") int size) {
        return employeeService.search(q, departmentId, status, page, size);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'MANAGER') or #id == principal.id")
    public EmployeeDtos.EmployeeResponse get(@PathVariable Long id) {
        return EmployeeDtos.EmployeeResponse.from(employeeService.getById(id));
    }

    @GetMapping("/team")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'MANAGER')")
    public List<EmployeeDtos.EmployeeResponse> myTeam(@AuthenticationPrincipal Employee me) {
        return employeeService.getTeam(me);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'HR')")
    public EmployeeDtos.OnboardResponse onboard(@Valid @RequestBody EmployeeDtos.CreateEmployeeRequest request,
                                                @AuthenticationPrincipal Employee me) {
        return employeeService.onboard(request, me);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR')")
    public EmployeeDtos.EmployeeResponse update(@PathVariable Long id,
                                                @RequestBody EmployeeDtos.UpdateEmployeeRequest request,
                                                @AuthenticationPrincipal Employee me) {
        return employeeService.update(id, request, me);
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR')")
    public EmployeeDtos.EmployeeResponse activate(@PathVariable Long id, @AuthenticationPrincipal Employee me) {
        return employeeService.activate(id, me);
    }

    @PostMapping("/{id}/offboard")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR')")
    public EmployeeDtos.EmployeeResponse offboard(@PathVariable Long id, @AuthenticationPrincipal Employee me) {
        return employeeService.offboard(id, me);
    }
}
