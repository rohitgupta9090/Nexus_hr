package com.zidio.nexushr.config;

import com.zidio.nexushr.attendance.Attendance;
import com.zidio.nexushr.attendance.AttendanceRepository;
import com.zidio.nexushr.employee.*;
import com.zidio.nexushr.leave.LeaveBalance;
import com.zidio.nexushr.leave.LeaveRequestRepository;
import com.zidio.nexushr.leave.LeaveBalanceRepository;
import com.zidio.nexushr.leave.LeaveRequest;
import com.zidio.nexushr.notification.Notification;
import com.zidio.nexushr.notification.NotificationRepository;
import com.zidio.nexushr.payroll.*;
import com.zidio.nexushr.performance.Goal;
import com.zidio.nexushr.performance.GoalRepository;
import com.zidio.nexushr.performance.PerformanceReviewRepository;
import com.zidio.nexushr.performance.PerformanceReview;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

/**
 * Seeds a realistic demo organisation on first start (empty DB only):
 * 4 departments, ~26 employees across roles, 60 days of attendance,
 * leave balances/requests, 3 processed payroll months, goals and reviews.
 * Demo credentials are printed to the log and documented in the README.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final DepartmentRepository departmentRepository;
    private final EmployeeRepository employeeRepository;
    private final AttendanceRepository attendanceRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final SalaryStructureRepository salaryStructureRepository;
    private final PayrollRunRepository payrollRunRepository;
    private final PayslipRepository payslipRepository;
    private final GoalRepository goalRepository;
    private final PerformanceReviewRepository reviewRepository;
    private final NotificationRepository notificationRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.seed.enabled}")
    private boolean seedEnabled;

    private final Random random = new Random(42);

    @Override
    @Transactional
    public void run(String... args) {
        if (!seedEnabled || employeeRepository.count() > 0) {
            return;
        }
        log.info("Seeding demo organisation...");

        // ---- Departments ----
        Department eng = departmentRepository.save(new Department("Engineering", "ENG",
                "Product engineering and platform teams",
                "Java, Spring Boot, React, SQL, Docker, Kubernetes, AWS"));
        Department hr = departmentRepository.save(new Department("Human Resources", "HR",
                "People operations and talent",
                "Recruitment, Onboarding, HR Analytics, Compliance, Communication"));
        Department fin = departmentRepository.save(new Department("Finance", "FIN",
                "Accounting, payroll and FP&A",
                "Accounting, Excel, Taxation, SAP, Financial Modelling"));
        Department sales = departmentRepository.save(new Department("Sales & Marketing", "SLS",
                "Revenue and growth",
                "CRM, Negotiation, Digital Marketing, SEO, Presentations"));

        // ---- Leadership & demo accounts ----
        Employee admin = employee("NX00001", "Aarav", "Sharma", "admin@nexushr.dev", "Admin@123",
                Role.ADMIN, EmployeeStatus.ACTIVE, hr, null, "Platform Administrator",
                LocalDate.now().minusYears(5), "HR Analytics, Compliance, Communication", 180000);
        Employee hrHead = employee("NX00002", "Priya", "Menon", "hr@nexushr.dev", "Hr@12345",
                Role.HR, EmployeeStatus.ACTIVE, hr, admin, "HR Director",
                LocalDate.now().minusYears(4), "Recruitment, Onboarding, HR Analytics, Communication", 150000);
        Employee engManager = employee("NX00003", "Rohan", "Iyer", "manager@nexushr.dev", "Manager@1",
                Role.MANAGER, EmployeeStatus.ACTIVE, eng, admin, "Engineering Manager",
                LocalDate.now().minusYears(3).minusMonths(4), "Java, Spring Boot, SQL, Docker, AWS", 160000);
        Employee salesManager = employee("NX00004", "Sneha", "Kulkarni", "sneha.kulkarni@nexushr.dev", "Manager@1",
                Role.MANAGER, EmployeeStatus.ACTIVE, sales, admin, "Sales Manager",
                LocalDate.now().minusYears(2).minusMonths(7), "CRM, Negotiation, Presentations", 140000);
        Employee finManager = employee("NX00005", "Vikram", "Rao", "vikram.rao@nexushr.dev", "Manager@1",
                Role.MANAGER, EmployeeStatus.ACTIVE, fin, admin, "Finance Controller",
                LocalDate.now().minusYears(6), "Accounting, Taxation, SAP, Financial Modelling", 155000);

        // ---- Team members ----
        String[][] people = {
                // first, last, dept, manager, designation, skills, basic(k), monthsTenure
                {"Ananya", "Desai", "ENG", "3", "Senior Backend Engineer", "Java, Spring Boot, SQL, Docker", "120", "30"},
                {"Karthik", "Nair", "ENG", "3", "Frontend Engineer", "React, TypeScript", "95", "18"},
                {"Ishaan", "Verma", "ENG", "3", "Backend Engineer", "Java, SQL", "90", "9"},
                {"Meera", "Pillai", "ENG", "3", "DevOps Engineer", "Docker, Kubernetes, AWS", "110", "26"},
                {"Aditya", "Singh", "ENG", "3", "Junior Developer", "Java", "60", "4"},
                {"Divya", "Reddy", "ENG", "3", "QA Engineer", "SQL, Java", "70", "14"},
                {"Employee", "Demo", "ENG", "3", "Full Stack Developer", "Java, React, SQL", "85", "12"},
                {"Nikhil", "Joshi", "SLS", "4", "Account Executive", "CRM, Negotiation", "75", "20"},
                {"Pooja", "Bhatt", "SLS", "4", "Marketing Specialist", "Digital Marketing, SEO", "65", "11"},
                {"Rahul", "Khanna", "SLS", "4", "Sales Associate", "CRM", "55", "6"},
                {"Tanvi", "Agarwal", "SLS", "4", "Content Strategist", "Digital Marketing, Presentations", "60", "16"},
                {"Arjun", "Mehta", "FIN", "5", "Senior Accountant", "Accounting, Excel, Taxation", "85", "40"},
                {"Kavya", "Shetty", "FIN", "5", "Payroll Specialist", "Accounting, Excel", "70", "22"},
                {"Siddharth", "Ghosh", "FIN", "5", "Financial Analyst", "Excel, Financial Modelling", "80", "8"},
                {"Riya", "Chopra", "HR", "2", "Talent Acquisition Lead", "Recruitment, Communication", "75", "28"},
                {"Manav", "Patel", "HR", "2", "HR Executive", "Onboarding, Communication", "55", "7"},
        };
        Map<String, Department> depts = Map.of("ENG", eng, "HR", hr, "FIN", fin, "SLS", sales);
        Map<String, Employee> managers = Map.of("2", hrHead, "3", engManager, "4", salesManager, "5", finManager);

        List<Employee> all = new ArrayList<>(List.of(admin, hrHead, engManager, salesManager, finManager));
        int code = 6;
        for (String[] p : people) {
            String email = (p[0] + "." + p[1] + "@nexushr.dev").toLowerCase();
            if (p[0].equals("Employee")) email = "employee@nexushr.dev";
            Employee e = employee(String.format("NX%05d", code++), p[0], p[1], email,
                    p[0].equals("Employee") ? "Employee@1" : "Nexus@123",
                    Role.EMPLOYEE, EmployeeStatus.ACTIVE, depts.get(p[2]), managers.get(p[3]), p[4],
                    LocalDate.now().minusMonths(Long.parseLong(p[7])), p[5],
                    Integer.parseInt(p[6]) * 1000);
            all.add(e);
        }

        // ---- Leave balances, attendance, goals for everyone ----
        int year = LocalDate.now().getYear();
        for (Employee e : all) {
            leaveBalance(e, year, LeaveRequest.Type.ANNUAL, 18);
            leaveBalance(e, year, LeaveRequest.Type.SICK, 10);
            leaveBalance(e, year, LeaveRequest.Type.CASUAL, 8);
            seedAttendance(e);
            seedGoals(e);
        }

        // ---- Leave requests: some history + pending ones for the demo ----
        seedLeaves(all);

        // ---- Performance reviews for team members ----
        for (Employee e : all) {
            if (e.getManager() != null && e.getRole() == Role.EMPLOYEE) {
                seedReview(e, e.getManager(), "2025-H2");
                seedReview(e, e.getManager(), "2026-H1");
            }
        }

        // ---- Three processed payroll months ----
        LocalDate now = LocalDate.now();
        for (int back = 3; back >= 1; back--) {
            LocalDate m = now.minusMonths(back);
            seedPayrollRun(m.getYear(), m.getMonthValue(), all);
        }

        // ---- A few notifications for the demo accounts ----
        notif(admin, "Welcome to NexusHR", "Your demo organisation has been provisioned with 21 employees.", "SYSTEM");
        notif(hrHead, "Payroll reminder", "Payroll run for this month has not been created yet.", "PAYROLL");
        notif(engManager, "Pending approvals", "You have leave requests waiting for your decision.", "LEAVE");

        log.info("Demo data ready. Logins -> admin@nexushr.dev/Admin@123, hr@nexushr.dev/Hr@12345, "
                + "manager@nexushr.dev/Manager@1, employee@nexushr.dev/Employee@1");
    }

    private Employee employee(String code, String first, String last, String email, String password,
                              Role role, EmployeeStatus status, Department dept, Employee manager,
                              String designation, LocalDate joined, String skills, int basicMonthly) {
        Employee e = new Employee();
        e.setEmployeeCode(code);
        e.setFirstName(first);
        e.setLastName(last);
        e.setEmail(email);
        e.setPassword(passwordEncoder.encode(password));
        e.setPhone("+91-98" + String.format("%08d", random.nextInt(100_000_000)));
        e.setRole(role);
        e.setStatus(status);
        e.setDepartment(dept);
        e.setManager(manager);
        e.setDesignation(designation);
        e.setJoiningDate(joined);
        e.setSkills(skills);
        e = employeeRepository.save(e);

        SalaryStructure s = new SalaryStructure();
        s.setEmployee(e);
        s.setBasic(BigDecimal.valueOf(basicMonthly));
        s.setHra(BigDecimal.valueOf(basicMonthly * 0.40));
        s.setAllowances(BigDecimal.valueOf(basicMonthly * 0.20));
        s.setEffectiveFrom(joined);
        salaryStructureRepository.save(s);
        return e;
    }

    private void leaveBalance(Employee e, int year, LeaveRequest.Type type, int allocated) {
        LeaveBalance b = new LeaveBalance();
        b.setEmployee(e);
        b.setYear(year);
        b.setType(type);
        b.setAllocated(allocated);
        b.setUsed(0);
        leaveBalanceRepository.save(b);
    }

    /** ~60 days of history with per-employee reliability so AI scores differ. */
    private void seedAttendance(Employee e) {
        double reliability = 0.75 + random.nextDouble() * 0.24; // 75-99%
        for (int back = 60; back >= 1; back--) {
            LocalDate day = LocalDate.now().minusDays(back);
            if (day.getDayOfWeek().getValue() > 5) continue;
            if (random.nextDouble() > reliability) continue; // absent

            Attendance a = new Attendance();
            a.setEmployee(e);
            a.setWorkDate(day);
            int minute = random.nextInt(75); // 8:45 - 10:00
            LocalTime in = LocalTime.of(8, 45).plusMinutes(minute);
            a.setCheckIn(in);
            LocalTime out = in.plusHours(8).plusMinutes(random.nextInt(90));
            a.setCheckOut(out);
            a.setWorkHours(Math.round((out.toSecondOfDay() - in.toSecondOfDay()) / 36.0) / 100.0);
            if (random.nextDouble() < 0.15) a.setStatus(Attendance.Status.WFH);
            else a.setStatus(in.isAfter(LocalTime.of(9, 30)) ? Attendance.Status.LATE : Attendance.Status.PRESENT);
            attendanceRepository.save(a);
        }
    }

    private void seedGoals(Employee e) {
        String[][] templates = {
                {"Complete quarterly OKRs", "Deliver the agreed objectives for this quarter"},
                {"Finish certification course", "Upskill via an approved learning path"},
                {"Improve code review turnaround", "Respond to assigned reviews within 24 hours"},
                {"Mentor a junior colleague", "Weekly pairing sessions and feedback"},
        };
        int count = 2 + random.nextInt(2);
        for (int i = 0; i < count; i++) {
            String[] t = templates[random.nextInt(templates.length)];
            Goal g = new Goal();
            g.setEmployee(e);
            g.setTitle(t[0]);
            g.setDescription(t[1]);
            g.setDueDate(LocalDate.now().plusDays(15 + random.nextInt(75)));
            g.setProgress(random.nextInt(101));
            g.setStatus(g.getProgress() == 0 ? Goal.Status.NOT_STARTED
                    : g.getProgress() == 100 ? Goal.Status.COMPLETED : Goal.Status.IN_PROGRESS);
            goalRepository.save(g);
        }
    }

    private void seedLeaves(List<Employee> all) {
        for (Employee e : all) {
            if (e.getManager() == null) continue;
            // Approved historical leave
            if (random.nextDouble() < 0.7) {
                LocalDate start = LocalDate.now().minusDays(20 + random.nextInt(40));
                int len = 1 + random.nextInt(3);
                LeaveRequest lr = new LeaveRequest();
                lr.setEmployee(e);
                lr.setType(random.nextDouble() < 0.5 ? LeaveRequest.Type.ANNUAL : LeaveRequest.Type.SICK);
                lr.setStartDate(start);
                lr.setEndDate(start.plusDays(len - 1));
                lr.setDays(len);
                lr.setReason("Personal");
                lr.setStatus(LeaveRequest.Status.APPROVED);
                lr.setApprover(e.getManager());
                lr.setDecidedAt(Instant.now());
                leaveRequestRepository.save(lr);
                leaveBalanceRepository.findByEmployeeIdAndYearAndType(e.getId(),
                                lr.getStartDate().getYear(), lr.getType())
                        .ifPresent(b -> { b.setUsed(b.getUsed() + lr.getDays()); leaveBalanceRepository.save(b); });
            }
            // Pending request for demo approval flow
            if (random.nextDouble() < 0.35) {
                LocalDate start = LocalDate.now().plusDays(5 + random.nextInt(20));
                LeaveRequest lr = new LeaveRequest();
                lr.setEmployee(e);
                lr.setType(LeaveRequest.Type.ANNUAL);
                lr.setStartDate(start);
                lr.setEndDate(start.plusDays(random.nextInt(3)));
                lr.setDays(1 + random.nextInt(3));
                lr.setReason("Family function");
                lr.setStatus(LeaveRequest.Status.PENDING);
                leaveRequestRepository.save(lr);
            }
        }
    }

    private void seedReview(Employee e, Employee reviewer, String cycle) {
        PerformanceReview r = new PerformanceReview();
        r.setEmployee(e);
        r.setReviewer(reviewer);
        r.setCycle(cycle);
        r.setRatingTechnical(2 + random.nextInt(4));
        r.setRatingCommunication(2 + random.nextInt(4));
        r.setRatingTeamwork(2 + random.nextInt(4));
        r.setRatingOwnership(2 + random.nextInt(4));
        r.setOverallRating(BigDecimal.valueOf(
                        r.getRatingTechnical() + r.getRatingCommunication()
                                + r.getRatingTeamwork() + r.getRatingOwnership())
                .divide(BigDecimal.valueOf(4), 2, RoundingMode.HALF_UP));
        r.setStrengths("Consistent delivery and collaboration");
        r.setImprovements("Broaden cross-functional exposure");
        r.setStatus(PerformanceReview.Status.ACKNOWLEDGED);
        reviewRepository.save(r);
    }

    private void seedPayrollRun(int year, int month, List<Employee> all) {
        PayrollRun run = new PayrollRun();
        run.setYear(year);
        run.setMonth(month);
        run.setStatus(PayrollRun.Status.PAID);
        run.setProcessedAt(Instant.now());
        run = payrollRunRepository.save(run);

        BigDecimal totalGross = BigDecimal.ZERO;
        BigDecimal totalNet = BigDecimal.ZERO;
        int count = 0;
        for (Employee e : all) {
            Optional<SalaryStructure> so = salaryStructureRepository
                    .findFirstByEmployeeIdOrderByEffectiveFromDesc(e.getId());
            if (so.isEmpty()) continue;
            SalaryStructure s = so.get();

            Payslip p = new Payslip();
            p.setPayrollRun(run);
            p.setEmployee(e);
            p.setBasic(s.getBasic());
            p.setHra(s.getHra());
            p.setAllowances(s.getAllowances());
            p.setGross(s.gross());
            p.setPfDeduction(s.getBasic().multiply(new BigDecimal("0.12")).setScale(2, RoundingMode.HALF_UP));
            p.setTaxDeduction(PayrollService.annualTax(s.gross().multiply(BigDecimal.valueOf(12)))
                    .divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP));
            p.setNetPay(p.getGross().subtract(p.getPfDeduction()).subtract(p.getTaxDeduction()));
            payslipRepository.save(p);
            totalGross = totalGross.add(p.getGross());
            totalNet = totalNet.add(p.getNetPay());
            count++;
        }
        run.setEmployeeCount(count);
        run.setTotalGross(totalGross);
        run.setTotalNet(totalNet);
        payrollRunRepository.save(run);
    }

    private void notif(Employee to, String title, String message, String type) {
        Notification n = new Notification();
        n.setRecipient(to);
        n.setTitle(title);
        n.setMessage(message);
        n.setType(type);
        notificationRepository.save(n);
    }
}
