package com.zidio.nexushr.performance;

import com.zidio.nexushr.common.BadRequestException;
import com.zidio.nexushr.common.NotFoundException;
import com.zidio.nexushr.employee.Employee;
import com.zidio.nexushr.employee.EmployeeRepository;
import com.zidio.nexushr.notification.NotificationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/performance")
@RequiredArgsConstructor
public class PerformanceController {

    private final GoalRepository goalRepository;
    private final PerformanceReviewRepository reviewRepository;
    private final EmployeeRepository employeeRepository;
    private final NotificationService notificationService;

    public record CreateGoalRequest(@NotBlank String title, String description,
                                    LocalDate dueDate, Long employeeId) {}

    public record UpdateGoalRequest(@Min(0) @Max(100) Integer progress, Goal.Status status) {}

    public record CreateReviewRequest(@NotNull Long employeeId,
                                      @NotBlank String cycle,
                                      @Min(1) @Max(5) int ratingTechnical,
                                      @Min(1) @Max(5) int ratingCommunication,
                                      @Min(1) @Max(5) int ratingTeamwork,
                                      @Min(1) @Max(5) int ratingOwnership,
                                      String strengths,
                                      String improvements) {}

    // ---- Goals ----

    @GetMapping("/goals/me")
    public List<Map<String, Object>> myGoals(@AuthenticationPrincipal Employee me) {
        return goalRepository.findByEmployeeIdOrderByDueDateAsc(me.getId()).stream().map(this::goalDto).toList();
    }

    @GetMapping("/goals/employee/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'MANAGER')")
    public List<Map<String, Object>> employeeGoals(@PathVariable Long id) {
        return goalRepository.findByEmployeeIdOrderByDueDateAsc(id).stream().map(this::goalDto).toList();
    }

    @PostMapping("/goals")
    public Map<String, Object> createGoal(@AuthenticationPrincipal Employee me,
                                          @Valid @RequestBody CreateGoalRequest request) {
        Employee target = me;
        if (request.employeeId() != null && !request.employeeId().equals(me.getId())) {
            target = employeeRepository.findById(request.employeeId())
                    .orElseThrow(() -> new NotFoundException("Employee not found"));
            boolean isManagerOfTarget = target.getManager() != null
                    && target.getManager().getId().equals(me.getId());
            boolean isHr = me.getRole().name().equals("HR") || me.getRole().name().equals("ADMIN");
            if (!isManagerOfTarget && !isHr) {
                throw new BadRequestException("You can only assign goals to your own team members");
            }
            notificationService.notify(target, "New goal assigned",
                    me.getFullName() + " assigned you a goal: " + request.title(), "PERFORMANCE");
        }
        Goal goal = new Goal();
        goal.setEmployee(target);
        goal.setTitle(request.title());
        goal.setDescription(request.description());
        goal.setDueDate(request.dueDate());
        return goalDto(goalRepository.save(goal));
    }

    @PatchMapping("/goals/{id}")
    public Map<String, Object> updateGoal(@PathVariable Long id, @AuthenticationPrincipal Employee me,
                                          @Valid @RequestBody UpdateGoalRequest request) {
        Goal goal = goalRepository.findById(id).orElseThrow(() -> new NotFoundException("Goal not found"));
        boolean isOwner = goal.getEmployee().getId().equals(me.getId());
        boolean isManagerOfOwner = goal.getEmployee().getManager() != null
                && goal.getEmployee().getManager().getId().equals(me.getId());
        if (!isOwner && !isManagerOfOwner) {
            throw new BadRequestException("You cannot update this goal");
        }
        if (request.progress() != null) {
            goal.setProgress(request.progress());
            if (request.progress() == 100) goal.setStatus(Goal.Status.COMPLETED);
            else if (request.progress() > 0 && goal.getStatus() == Goal.Status.NOT_STARTED) {
                goal.setStatus(Goal.Status.IN_PROGRESS);
            }
        }
        if (request.status() != null) goal.setStatus(request.status());
        return goalDto(goalRepository.save(goal));
    }

    // ---- Reviews ----

    @GetMapping("/reviews/me")
    public List<Map<String, Object>> myReviews(@AuthenticationPrincipal Employee me) {
        return reviewRepository.findByEmployeeIdOrderByCreatedAtDesc(me.getId()).stream()
                .map(this::reviewDto).toList();
    }

    @GetMapping("/reviews/employee/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'MANAGER')")
    public List<Map<String, Object>> employeeReviews(@PathVariable Long id) {
        return reviewRepository.findByEmployeeIdOrderByCreatedAtDesc(id).stream()
                .map(this::reviewDto).toList();
    }

    @PostMapping("/reviews")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'MANAGER')")
    public Map<String, Object> createReview(@AuthenticationPrincipal Employee me,
                                            @Valid @RequestBody CreateReviewRequest request) {
        Employee target = employeeRepository.findById(request.employeeId())
                .orElseThrow(() -> new NotFoundException("Employee not found"));

        PerformanceReview review = new PerformanceReview();
        review.setEmployee(target);
        review.setReviewer(me);
        review.setCycle(request.cycle());
        review.setRatingTechnical(request.ratingTechnical());
        review.setRatingCommunication(request.ratingCommunication());
        review.setRatingTeamwork(request.ratingTeamwork());
        review.setRatingOwnership(request.ratingOwnership());
        BigDecimal overall = BigDecimal.valueOf(
                        request.ratingTechnical() + request.ratingCommunication()
                                + request.ratingTeamwork() + request.ratingOwnership())
                .divide(BigDecimal.valueOf(4), 2, RoundingMode.HALF_UP);
        review.setOverallRating(overall);
        review.setStrengths(request.strengths());
        review.setImprovements(request.improvements());

        notificationService.notify(target, "Performance review submitted",
                me.getFullName() + " submitted your " + request.cycle() + " review. Overall rating: " + overall,
                "PERFORMANCE");
        return reviewDto(reviewRepository.save(review));
    }

    @PostMapping("/reviews/{id}/acknowledge")
    public Map<String, Object> acknowledge(@PathVariable Long id, @AuthenticationPrincipal Employee me) {
        PerformanceReview review = reviewRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Review not found"));
        if (!review.getEmployee().getId().equals(me.getId())) {
            throw new BadRequestException("You can only acknowledge your own reviews");
        }
        review.setStatus(PerformanceReview.Status.ACKNOWLEDGED);
        return reviewDto(reviewRepository.save(review));
    }

    private Map<String, Object> goalDto(Goal g) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", g.getId());
        m.put("title", g.getTitle());
        m.put("description", g.getDescription());
        m.put("dueDate", g.getDueDate());
        m.put("progress", g.getProgress());
        m.put("status", g.getStatus().name());
        return m;
    }

    private Map<String, Object> reviewDto(PerformanceReview r) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", r.getId());
        m.put("cycle", r.getCycle());
        m.put("employeeId", r.getEmployee().getId());
        m.put("employeeName", r.getEmployee().getFullName());
        m.put("reviewerName", r.getReviewer().getFullName());
        m.put("ratingTechnical", r.getRatingTechnical());
        m.put("ratingCommunication", r.getRatingCommunication());
        m.put("ratingTeamwork", r.getRatingTeamwork());
        m.put("ratingOwnership", r.getRatingOwnership());
        m.put("overallRating", r.getOverallRating());
        m.put("strengths", r.getStrengths());
        m.put("improvements", r.getImprovements());
        m.put("status", r.getStatus().name());
        m.put("createdAt", r.getCreatedAt());
        return m;
    }
}
