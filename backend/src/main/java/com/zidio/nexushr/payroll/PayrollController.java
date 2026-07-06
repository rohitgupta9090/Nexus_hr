package com.zidio.nexushr.payroll;

import com.zidio.nexushr.employee.Employee;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/payroll")
@RequiredArgsConstructor
public class PayrollController {

    private final PayrollService payrollService;
    private final PayrollRunRepository payrollRunRepository;
    private final PayslipRepository payslipRepository;
    private final SalaryStructureRepository salaryStructureRepository;

    public record CreateRunRequest(@NotNull Integer year, @NotNull Integer month) {}

    @GetMapping("/runs")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR')")
    public List<Map<String, Object>> runs() {
        return payrollRunRepository.findAllByOrderByYearDescMonthDesc().stream()
                .map(this::runDto).toList();
    }

    @PostMapping("/runs")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR')")
    public Map<String, Object> createRun(@RequestBody CreateRunRequest request,
                                         @AuthenticationPrincipal Employee me) {
        return runDto(payrollService.createRun(request.year(), request.month(), me));
    }

    @PostMapping("/runs/{id}/process")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR')")
    public Map<String, Object> processRun(@PathVariable Long id, @AuthenticationPrincipal Employee me) {
        return runDto(payrollService.processRun(id, me));
    }

    @GetMapping("/runs/{id}/payslips")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR')")
    public List<Map<String, Object>> runPayslips(@PathVariable Long id) {
        return payslipRepository.findByPayrollRunId(id).stream().map(this::payslipDtoWithEmployee).toList();
    }

    @GetMapping("/payslips/me")
    public List<Map<String, Object>> myPayslips(@AuthenticationPrincipal Employee me) {
        return payslipRepository.findByEmployeeIdOrderByIdDesc(me.getId()).stream()
                .map(this::payslipDto).toList();
    }

    @GetMapping("/salary/me")
    public Map<String, Object> mySalary(@AuthenticationPrincipal Employee me) {
        return salaryStructureRepository.findFirstByEmployeeIdOrderByEffectiveFromDesc(me.getId())
                .<Map<String, Object>>map(s -> Map.of(
                        "basic", s.getBasic(), "hra", s.getHra(),
                        "allowances", s.getAllowances(), "gross", s.gross(),
                        "effectiveFrom", s.getEffectiveFrom()))
                .orElse(Map.of());
    }

    private Map<String, Object> runDto(PayrollRun run) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", run.getId());
        m.put("year", run.getYear());
        m.put("month", run.getMonth());
        m.put("status", run.getStatus().name());
        m.put("processedAt", run.getProcessedAt());
        m.put("employeeCount", run.getEmployeeCount());
        m.put("totalGross", run.getTotalGross());
        m.put("totalNet", run.getTotalNet());
        return m;
    }

    private Map<String, Object> payslipDto(Payslip p) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", p.getId());
        m.put("year", p.getPayrollRun().getYear());
        m.put("month", p.getPayrollRun().getMonth());
        m.put("basic", p.getBasic());
        m.put("hra", p.getHra());
        m.put("allowances", p.getAllowances());
        m.put("gross", p.getGross());
        m.put("taxDeduction", p.getTaxDeduction());
        m.put("pfDeduction", p.getPfDeduction());
        m.put("unpaidLeaveDeduction", p.getUnpaidLeaveDeduction());
        m.put("netPay", p.getNetPay());
        return m;
    }

    private Map<String, Object> payslipDtoWithEmployee(Payslip p) {
        Map<String, Object> m = payslipDto(p);
        m.put("employeeId", p.getEmployee().getId());
        m.put("employeeName", p.getEmployee().getFullName());
        m.put("employeeCode", p.getEmployee().getEmployeeCode());
        return m;
    }
}
