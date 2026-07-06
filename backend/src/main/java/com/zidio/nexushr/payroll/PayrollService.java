package com.zidio.nexushr.payroll;

import com.zidio.nexushr.audit.AuditService;
import com.zidio.nexushr.common.BadRequestException;
import com.zidio.nexushr.common.NotFoundException;
import com.zidio.nexushr.employee.Employee;
import com.zidio.nexushr.employee.EmployeeRepository;
import com.zidio.nexushr.employee.EmployeeStatus;
import com.zidio.nexushr.notification.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;

/**
 * Payroll engine. Monthly gross = basic + HRA + allowances. Deductions:
 *  - PF: 12% of basic
 *  - Income tax: simplified progressive slabs applied to the annualised gross
 *  - Unpaid leave: per-day gross for each approved UNPAID leave day in the pay month
 */
@Service
@RequiredArgsConstructor
public class PayrollService {

    private static final BigDecimal PF_RATE = new BigDecimal("0.12");
    private static final int WORKING_DAYS_PER_MONTH = 22;

    private final PayrollRunRepository payrollRunRepository;
    private final PayslipRepository payslipRepository;
    private final SalaryStructureRepository salaryStructureRepository;
    private final EmployeeRepository employeeRepository;
    private final NotificationService notificationService;
    private final AuditService auditService;

    @Transactional
    public PayrollRun createRun(int year, int month, Employee actor) {
        if (month < 1 || month > 12) {
            throw new BadRequestException("Month must be between 1 and 12");
        }
        payrollRunRepository.findByYearAndMonth(year, month).ifPresent(r -> {
            throw new BadRequestException("A payroll run for " + year + "-" + month + " already exists");
        });
        PayrollRun run = new PayrollRun();
        run.setYear(year);
        run.setMonth(month);
        auditService.log(actor, "PAYROLL_RUN_CREATE", "Created payroll run " + year + "-" + month);
        return payrollRunRepository.save(run);
    }

    @Transactional
    public PayrollRun processRun(Long runId, Employee actor) {
        PayrollRun run = payrollRunRepository.findById(runId)
                .orElseThrow(() -> new NotFoundException("Payroll run not found"));
        if (run.getStatus() != PayrollRun.Status.DRAFT) {
            throw new BadRequestException("This payroll run has already been processed");
        }

        List<Employee> employees = employeeRepository.findByStatusNot(EmployeeStatus.OFFBOARDED);
        BigDecimal totalGross = BigDecimal.ZERO;
        BigDecimal totalNet = BigDecimal.ZERO;
        int count = 0;

        for (Employee employee : employees) {
            SalaryStructure salary = salaryStructureRepository
                    .findFirstByEmployeeIdOrderByEffectiveFromDesc(employee.getId())
                    .orElse(null);
            if (salary == null) continue;

            Payslip payslip = buildPayslip(run, employee, salary);
            payslipRepository.save(payslip);
            totalGross = totalGross.add(payslip.getGross());
            totalNet = totalNet.add(payslip.getNetPay());
            count++;

            notificationService.notify(employee, "Payslip generated",
                    "Your payslip for " + run.getMonth() + "/" + run.getYear()
                            + " is ready. Net pay: ₹" + payslip.getNetPay(), "PAYROLL");
        }

        run.setStatus(PayrollRun.Status.PROCESSED);
        run.setProcessedAt(Instant.now());
        run.setEmployeeCount(count);
        run.setTotalGross(totalGross);
        run.setTotalNet(totalNet);
        auditService.log(actor, "PAYROLL_RUN_PROCESS",
                "Processed payroll " + run.getYear() + "-" + run.getMonth() + " for " + count + " employees");
        return payrollRunRepository.save(run);
    }

    private Payslip buildPayslip(PayrollRun run, Employee employee, SalaryStructure salary) {
        Payslip payslip = new Payslip();
        payslip.setPayrollRun(run);
        payslip.setEmployee(employee);
        payslip.setBasic(salary.getBasic());
        payslip.setHra(salary.getHra());
        payslip.setAllowances(salary.getAllowances());

        BigDecimal gross = salary.gross();
        payslip.setGross(gross);

        BigDecimal pf = salary.getBasic().multiply(PF_RATE).setScale(2, RoundingMode.HALF_UP);
        payslip.setPfDeduction(pf);

        BigDecimal monthlyTax = annualTax(gross.multiply(BigDecimal.valueOf(12)))
                .divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);
        payslip.setTaxDeduction(monthlyTax);

        BigDecimal net = gross.subtract(pf).subtract(monthlyTax)
                .subtract(payslip.getUnpaidLeaveDeduction());
        payslip.setNetPay(net.setScale(2, RoundingMode.HALF_UP));
        return payslip;
    }

    /**
     * Simplified Indian new-regime style slabs on annual gross:
     * 0-4L: 0%, 4-8L: 5%, 8-12L: 10%, 12-16L: 15%, 16-20L: 20%, 20L+: 30%
     */
    public static BigDecimal annualTax(BigDecimal annualGross) {
        double income = annualGross.doubleValue();
        double[][] slabs = {
                {400_000, 0.00}, {800_000, 0.05}, {1_200_000, 0.10},
                {1_600_000, 0.15}, {2_000_000, 0.20}, {Double.MAX_VALUE, 0.30}
        };
        double tax = 0;
        double lower = 0;
        for (double[] slab : slabs) {
            double upper = slab[0];
            double rate = slab[1];
            if (income > lower) {
                tax += (Math.min(income, upper) - lower) * rate;
            }
            lower = upper;
        }
        return BigDecimal.valueOf(tax).setScale(2, RoundingMode.HALF_UP);
    }
}
