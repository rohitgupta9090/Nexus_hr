package com.zidio.nexushr.ai;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class InsightsController {

    private final InsightsService insightsService;
    private final OpenAiNarrativeService narrativeService;

    @GetMapping("/insights")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'MANAGER')")
    public Map<String, Object> orgInsights() {
        List<InsightsService.EmployeeInsight> all = insightsService.analyzeAll();

        long high = all.stream().filter(i -> i.riskLevel().equals("HIGH")).count();
        long medium = all.stream().filter(i -> i.riskLevel().equals("MEDIUM")).count();
        double avgEngagement = all.stream().mapToInt(InsightsService.EmployeeInsight::engagementScore)
                .average().orElse(0);

        // Aggregate skill gaps across the org
        Map<String, Long> gapCounts = new HashMap<>();
        all.forEach(i -> i.skillGaps().forEach(g -> gapCounts.merge(g, 1L, Long::sum)));
        List<Map<String, Object>> topGaps = gapCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(8)
                .map(e -> Map.<String, Object>of("skill", e.getKey(), "employeesMissing", e.getValue()))
                .toList();

        String facts = String.format(
                "Workforce: %d employees analyzed. High attrition risk: %d, medium: %d. "
                        + "Average engagement score: %.0f/100. Top skill gaps: %s. Highest-risk employees: %s",
                all.size(), high, medium, avgEngagement,
                gapCounts.keySet().stream().limit(5).toList(),
                all.stream().limit(3).map(i -> i.employeeName() + " (" + i.attritionRisk() + "%)").toList());
        String narrative = narrativeService.narrate(facts);
        if (narrative == null) {
            narrative = String.format(
                    "Across %d active employees, %d show high attrition risk and %d medium risk; "
                            + "average engagement is %.0f/100. %s Prioritise retention 1:1s with the highest-risk "
                            + "employees and close the most common skill gaps through targeted training.",
                    all.size(), high, medium, avgEngagement,
                    topGaps.isEmpty() ? "" : "The most common skill gap is " + topGaps.get(0).get("skill") + ". ");
        }

        Map<String, Object> result = new HashMap<>();
        result.put("totalAnalyzed", all.size());
        result.put("highRiskCount", high);
        result.put("mediumRiskCount", medium);
        result.put("avgEngagement", Math.round(avgEngagement));
        result.put("topSkillGaps", topGaps);
        result.put("insights", all);
        result.put("narrative", narrative);
        result.put("llmEnabled", narrativeService.isEnabled());
        return result;
    }

    @GetMapping("/insights/employee/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'MANAGER') or #id == principal.id")
    public InsightsService.EmployeeInsight employeeInsight(@PathVariable Long id) {
        return insightsService.analyzeById(id);
    }
}
