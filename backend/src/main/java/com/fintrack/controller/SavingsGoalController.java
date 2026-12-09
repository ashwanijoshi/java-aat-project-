package com.fintrack.controller;

import com.fintrack.dto.ApiResponse;
import com.fintrack.dto.goal.GoalContributionRequest;
import com.fintrack.dto.goal.SavingsGoalRequest;
import com.fintrack.dto.goal.SavingsGoalResponse;
import com.fintrack.security.UserPrincipal;
import com.fintrack.service.SavingsGoalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/savings-goals")
@RequiredArgsConstructor
public class SavingsGoalController {

    private final SavingsGoalService savingsGoalService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<SavingsGoalResponse>>> getGoals(@AuthenticationPrincipal UserPrincipal principal) {
        List<SavingsGoalResponse> goals = savingsGoalService.getUserGoals(principal.getId());
        return ResponseEntity.ok(ApiResponse.success(goals));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<SavingsGoalResponse>> createGoal(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody SavingsGoalRequest request) {
        SavingsGoalResponse response = savingsGoalService.createGoal(principal.getId(), request);
        return ResponseEntity.ok(ApiResponse.success(response, "Savings goal created successfully"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<SavingsGoalResponse>> updateGoal(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody SavingsGoalRequest request) {
        SavingsGoalResponse response = savingsGoalService.updateGoal(principal.getId(), id, request);
        return ResponseEntity.ok(ApiResponse.success(response, "Savings goal updated successfully"));
    }

    @PostMapping("/{id}/contribute")
    public ResponseEntity<ApiResponse<SavingsGoalResponse>> addContribution(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody GoalContributionRequest request) {
        SavingsGoalResponse response = savingsGoalService.addContribution(principal.getId(), id, request);
        return ResponseEntity.ok(ApiResponse.success(response, "Contribution added successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteGoal(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {
        savingsGoalService.deleteGoal(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.success(null, "Savings goal deleted successfully"));
    }
}
