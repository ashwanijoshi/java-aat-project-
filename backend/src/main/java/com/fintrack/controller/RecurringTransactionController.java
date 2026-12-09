package com.fintrack.controller;

import com.fintrack.dto.ApiResponse;
import com.fintrack.dto.recurring.RecurringTransactionRequest;
import com.fintrack.dto.recurring.RecurringTransactionResponse;
import com.fintrack.security.UserPrincipal;
import com.fintrack.service.RecurringTransactionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/recurring")
@RequiredArgsConstructor
public class RecurringTransactionController {

    private final RecurringTransactionService recurringService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<RecurringTransactionResponse>>> getRecurring(@AuthenticationPrincipal UserPrincipal principal) {
        List<RecurringTransactionResponse> list = recurringService.getUserRecurring(principal.getId());
        return ResponseEntity.ok(ApiResponse.success(list));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RecurringTransactionResponse>> createRecurring(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody RecurringTransactionRequest request) {
        RecurringTransactionResponse response = recurringService.createRecurring(principal.getId(), request);
        return ResponseEntity.ok(ApiResponse.success(response, "Recurring transaction created successfully"));
    }

    @PatchMapping("/{id}/toggle")
    public ResponseEntity<ApiResponse<RecurringTransactionResponse>> toggleStatus(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {
        RecurringTransactionResponse response = recurringService.toggleStatus(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.success(response, "Recurring transaction status updated"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteRecurring(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {
        recurringService.deleteRecurring(principal.getId(), id);
        return ResponseEntity.ok(ApiResponse.success(null, "Recurring transaction deleted successfully"));
    }
}
