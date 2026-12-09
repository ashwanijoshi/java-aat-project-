package com.fintrack.dto.report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FinancialReportResponse {
    private LocalDate startDate;
    private LocalDate endDate;
    private BigDecimal totalIncome;
    private BigDecimal totalExpense;
    private BigDecimal netSavings;
    private double savingsRate;
    private BigDecimal averageDailyExpense;
    private HighestExpenseDto highestExpense;
    private List<DashboardSummaryResponse.CategorySpendingDto> categoryExpenses;
    private List<DashboardSummaryResponse.CategorySpendingDto> categoryIncomes;
    private List<DashboardSummaryResponse.MonthlyTrendDto> monthlyBreakdown;
    private List<String> ruleBasedInsights;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HighestExpenseDto {
        private String title;
        private BigDecimal amount;
        private String categoryName;
        private LocalDate date;
    }
}
