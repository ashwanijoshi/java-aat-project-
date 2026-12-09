package com.fintrack.dto.budget;

import com.fintrack.entity.Budget;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BudgetResponse {
    private Long id;
    private Long categoryId;
    private String categoryName;
    private String categoryColor;
    private String categoryIcon;
    private String name;
    private BigDecimal amount;
    private BigDecimal spent;
    private BigDecimal remaining;
    private double percentageSpent;
    private Budget.BudgetPeriod period;
    private LocalDate startDate;
    private LocalDate endDate;
    private String status; // NORMAL, WARNING_75, WARNING_90, EXCEEDED
}
