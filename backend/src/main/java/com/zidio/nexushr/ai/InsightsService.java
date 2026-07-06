package com.zidio.nexushr.ai;

import com.zidio.nexushr.attendance.AttendanceService;
import com.zidio.nexushr.employee.Employee;
import com.zidio.nexushr.employee.EmployeeRepository;
import com.zidio.nexushr.employee.EmployeeStatus;
import com.zidio.nexushr.leave.LeaveRequestRepository;
import com.zidio.nexushr.leave.LeaveBalanceRepository;
import com.zidio.nexushr.leave.LeaveRequest;
import com.zidio.nexushr.payroll.SalaryStructure;
import com.zidio.nexushr.payroll.SalaryStructureRepository;
import com.zidio.nexushr.performance.GoalRepository;
import com.zidio.nexushr.performance.PerformanceReviewRepository;
import com.zidio.nexushr.performance.PerformanceReview;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Explainable workforce-intelligence engine.
 *
 * Attrition risk is a weighted composite of signals HR research links to
 * turnover: low engagement, poor attendance, weak recent ratings, below-band
 * pay, high leave churn, and early tenure. Every factor is surfaced so HR can
 * act on the "why", not just the score. An optional LLM layer (OpenAI) turns
 * the numbers into a narrative; without a key it falls back to templates.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InsightsService {

    private final EmployeeRepository employeeRepository;
    private final AttendanceService attendanceService;
    private final LeaveRequestRepository leaveRequestRepository;
    private final PerformanceReviewRepository reviewRepository;
    private final GoalRepository goalRepository;
    private final SalaryStructureRepository salaryStructureRepository;

    public record Factor(String name, double weight, double score, String detail) {}

    public record EmployeeInsight(
            Long employeeId, String employeeName, String department, String designation,
            int attritionRisk, String riskLevel, int engagementScore,
            List<Factor> factors, List<String> skillGaps, String recommendation) {}

    public EmployeeInsight analyzeById(Long employeeId) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new com.zidio.nexushr.common.NotFoundException("Employee not found: " + employeeId));
        return analyze(employee);
    }

    public EmployeeInsight analyze(Employee employee) {
        List<Factor> factors = new ArrayList<>();

        // 1. Attendance (weight 20): low presence signals disengagement
        double attendanceRate = attendanceService.attendanceRate(employee.getId(), 60);
        factors.add(new Factor("Attendance", 0.20, attendanceRate,
                String.format("%.0f%% attendance over the last 60 days", attendanceRate)));

        // 2. Performance (weight 25): latest review rating scaled to 0-100
        Optional<PerformanceReview> lastReview =
                reviewRepository.findFirstByEmployeeIdOrderByCreatedAtDesc(employee.getId());
        double performanceScore = lastReview
                .map(r -> r.getOverallRating().doubleValue() / 5.0 * 100).orElse(60.0);
        factors.add(new Factor("Performance", 0.25, performanceScore,
                lastReview.map(r -> "Latest review rating " + r.getOverallRating() + "/5 (" + r.getCycle() + ")")
                        .orElse("No review on record yet")));

        // 3. Goal momentum (weight 15): average progress across goals
        var goals = goalRepository.findByEmployeeIdOrderByDueDateAsc(employee.getId());
        double goalScore = goals.isEmpty() ? 50.0
                : goals.stream().mapToInt(g -> g.getProgress()).average().orElse(50);
        factors.add(new Factor("Goal momentum", 0.15, goalScore,
                goals.isEmpty() ? "No goals set" : String.format("Average goal progress %.0f%%", goalScore)));

        // 4. Compensation position (weight 20): pay vs department average
        double compScore = compensationScore(employee);
        factors.add(new Factor("Compensation position", 0.20, compScore,
                compScore < 45 ? "Paid below department average" :
                        compScore > 55 ? "Paid above department average" : "Paid near department average"));

        // 5. Leave churn (weight 10): many recent leave requests can signal burnout or checkout
        long recentLeaves = leaveRequestRepository.countByEmployeeIdAndStatusAndCreatedAtAfter(
                employee.getId(), LeaveRequest.Status.APPROVED,
                Instant.now().minus(90, ChronoUnit.DAYS));
        double leaveScore = Math.max(0, 100 - recentLeaves * 18);
        factors.add(new Factor("Leave pattern", 0.10, leaveScore,
                recentLeaves + " approved leave request(s) in the last 90 days"));

        // 6. Tenure stability (weight 10): first year is the highest-churn window
        double tenureScore = tenureScore(employee);
        factors.add(new Factor("Tenure", 0.10, tenureScore, tenureDetail(employee)));

        double wellbeing = factors.stream().mapToDouble(f -> f.weight() * f.score()).sum();
        int engagementScore = (int) Math.round(wellbeing);
        int attritionRisk = (int) Math.round(100 - wellbeing);

        List<String> skillGaps = skillGaps(employee);
        String riskLevel = attritionRisk >= 60 ? "HIGH" : attritionRisk >= 35 ? "MEDIUM" : "LOW";

        return new EmployeeInsight(
                employee.getId(), employee.getFullName(),
                employee.getDepartment() != null ? employee.getDepartment().getName() : null,
                employee.getDesignation(),
                attritionRisk, riskLevel, engagementScore,
                factors, skillGaps, recommendation(employee, attritionRisk, factors, skillGaps));
    }

    public List<EmployeeInsight> analyzeAll() {
        return employeeRepository.findByStatusNot(EmployeeStatus.OFFBOARDED).stream()
                .map(this::analyze)
                .sorted(Comparator.comparingInt(EmployeeInsight::attritionRisk).reversed())
                .toList();
    }

    private double compensationScore(Employee employee) {
        if (employee.getDepartment() == null) return 50;
        Optional<SalaryStructure> mine =
                salaryStructureRepository.findFirstByEmployeeIdOrderByEffectiveFromDesc(employee.getId());
        if (mine.isEmpty()) return 50;

        List<Employee> peers = employeeRepository.findByStatusNot(EmployeeStatus.OFFBOARDED).stream()
                .filter(e -> e.getDepartment() != null
                        && e.getDepartment().getId().equals(employee.getDepartment().getId()))
                .toList();
        double avg = peers.stream()
                .map(p -> salaryStructureRepository.findFirstByEmployeeIdOrderByEffectiveFromDesc(p.getId()))
                .filter(Optional::isPresent)
                .mapToDouble(s -> s.get().gross().doubleValue())
                .average().orElse(0);
        if (avg == 0) return 50;

        double ratio = mine.get().gross().doubleValue() / avg;
        // ratio 0.7 -> ~20, 1.0 -> 50, 1.3 -> ~80
        return Math.max(0, Math.min(100, 50 + (ratio - 1.0) * 100));
    }

    private double tenureScore(Employee employee) {
        if (employee.getJoiningDate() == null) return 50;
        long months = ChronoUnit.MONTHS.between(employee.getJoiningDate(), LocalDate.now());
        if (months < 6) return 35;
        if (months < 12) return 45;
        if (months < 36) return 70;
        return 85;
    }

    private String tenureDetail(Employee employee) {
        if (employee.getJoiningDate() == null) return "Joining date unknown";
        long months = ChronoUnit.MONTHS.between(employee.getJoiningDate(), LocalDate.now());
        return months < 12 ? months + " month(s) tenure — first-year attrition window"
                : String.format("%.1f years tenure", months / 12.0);
    }

    private List<String> skillGaps(Employee employee) {
        if (employee.getDepartment() == null || employee.getDepartment().getRequiredSkills() == null) {
            return List.of();
        }
        Set<String> mine = new HashSet<>();
        if (employee.getSkills() != null) {
            for (String s : employee.getSkills().split(",")) mine.add(s.trim().toLowerCase());
        }
        List<String> gaps = new ArrayList<>();
        for (String required : employee.getDepartment().getRequiredSkills().split(",")) {
            String skill = required.trim();
            if (!skill.isEmpty() && !mine.contains(skill.toLowerCase())) gaps.add(skill);
        }
        return gaps;
    }

    private String recommendation(Employee employee, int risk, List<Factor> factors, List<String> gaps) {
        StringBuilder sb = new StringBuilder();
        Factor weakest = factors.stream().min(Comparator.comparingDouble(Factor::score)).orElse(null);
        if (risk >= 60) {
            sb.append("Schedule a 1:1 retention conversation within the next week. ");
        } else if (risk >= 35) {
            sb.append("Monitor engagement over the next quarter. ");
        } else {
            sb.append("Healthy profile — consider for stretch assignments or mentoring roles. ");
        }
        if (weakest != null && weakest.score() < 50) {
            sb.append("Weakest signal: ").append(weakest.name().toLowerCase())
                    .append(" (").append(weakest.detail()).append("). ");
        }
        if (!gaps.isEmpty()) {
            sb.append("Recommend training in: ").append(String.join(", ", gaps)).append(".");
        }
        return sb.toString().trim();
    }
}
