package com.fintrack.dto.goal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class GoalContributionRequest {
    private Long accountId; // Optional: deduct from this account

    @NotNull(message = "Contribution amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
    private BigDecimal amount;

    private LocalDate contributionDate = LocalDate.now();
    private String notes;
}
