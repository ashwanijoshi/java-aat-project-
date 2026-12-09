package com.fintrack.dto.report;

import com.fintrack.dto.budget.BudgetResponse;
import com.fintrack.dto.recurring.RecurringTransactionResponse;
import com.fintrack.dto.transaction.TransactionResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardSummaryResponse {
    private BigDecimal totalBalance;
    private BigDecimal currentMonthIncome;
    private BigDecimal currentMonthExpense;
    private BigDecimal currentMonthSavings;
    private double savingsRate;
    private BigDecimal prevMonthIncome;
    private BigDecimal prevMonthExpense;
    private double incomeGrowthPercentage;
    private double expenseGrowthPercentage;
    private BigDecimal monthlyBudgetLimit;
    private BigDecimal monthlyBudgetSpent;
    private double monthlyBudgetUsagePercentage;
    private List<TransactionResponse> recentTransactions;
    private List<RecurringTransactionResponse> upcomingRecurring;
    private List<CategorySpendingDto> topSpendingCategories;
    private List<MonthlyTrendDto> monthlyExpenseTrend;
    private List<BudgetResponse> activeBudgets;
    private List<String> smartInsights;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CategorySpendingDto {
        private Long categoryId;
        private String categoryName;
        private String color;
        private BigDecimal amount;
        private double percentage;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MonthlyTrendDto {
        private String month;
        private BigDecimal income;
        private BigDecimal expense;
        private BigDecimal savings;
    }
}
