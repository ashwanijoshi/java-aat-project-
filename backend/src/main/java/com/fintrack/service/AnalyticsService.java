package com.fintrack.service;

import com.fintrack.dto.budget.BudgetResponse;
import com.fintrack.dto.recurring.RecurringTransactionResponse;
import com.fintrack.dto.report.DashboardSummaryResponse;
import com.fintrack.dto.report.FinancialReportResponse;
import com.fintrack.dto.transaction.TransactionResponse;
import com.fintrack.entity.Account;
import com.fintrack.entity.Transaction;
import com.fintrack.repository.AccountRepository;
import com.fintrack.repository.BudgetRepository;
import com.fintrack.repository.RecurringTransactionRepository;
import com.fintrack.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final BudgetRepository budgetRepository;
    private final RecurringTransactionRepository recurringRepository;
    private final BudgetService budgetService;
    private final TransactionService transactionService;

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getDashboardSummary(Long userId) {
        LocalDate now = LocalDate.now();
        LocalDate startOfMonth = now.with(TemporalAdjusters.firstDayOfMonth());
        LocalDate endOfMonth = now.with(TemporalAdjusters.lastDayOfMonth());

        LocalDate startOfPrevMonth = now.minusMonths(1).with(TemporalAdjusters.firstDayOfMonth());
        LocalDate endOfPrevMonth = now.minusMonths(1).with(TemporalAdjusters.lastDayOfMonth());

        // 1. Total balance across all user accounts
        List<Account> accounts = accountRepository.findByUserIdAndActiveTrueOrderByNameAsc(userId);
        BigDecimal totalBalance = accounts.stream()
                .map(Account::getBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // 2. Current month income and expenses
        BigDecimal currentIncome = transactionRepository.sumAmountByUserIdAndTypeAndDateRange(
                userId, Transaction.TransactionType.INCOME, startOfMonth, endOfMonth);
        BigDecimal currentExpense = transactionRepository.sumAmountByUserIdAndTypeAndDateRange(
                userId, Transaction.TransactionType.EXPENSE, startOfMonth, endOfMonth);
        BigDecimal currentSavings = currentIncome.subtract(currentExpense);

        double savingsRate = currentIncome.compareTo(BigDecimal.ZERO) > 0
                ? currentSavings.divide(currentIncome, 4, RoundingMode.HALF_UP).doubleValue() * 100.0
                : 0.0;

        // 3. Previous month income & expense
        BigDecimal prevIncome = transactionRepository.sumAmountByUserIdAndTypeAndDateRange(
                userId, Transaction.TransactionType.INCOME, startOfPrevMonth, endOfPrevMonth);
        BigDecimal prevExpense = transactionRepository.sumAmountByUserIdAndTypeAndDateRange(
                userId, Transaction.TransactionType.EXPENSE, startOfPrevMonth, endOfPrevMonth);

        double incomeGrowth = calculatePercentageChange(prevIncome, currentIncome);
        double expenseGrowth = calculatePercentageChange(prevExpense, currentExpense);

        // 4. Monthly budget usage
        List<BudgetResponse> activeBudgets = budgetRepository.findActiveBudgets(userId, now).stream()
                .map(budgetService::calculateBudgetStatus)
                .toList();

        BigDecimal monthlyBudgetLimit = activeBudgets.stream()
                .filter(b -> b.getCategoryId() == null)
                .map(BudgetResponse::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal monthlyBudgetSpent = activeBudgets.stream()
                .filter(b -> b.getCategoryId() == null)
                .map(BudgetResponse::getSpent)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        double budgetUsage = monthlyBudgetLimit.compareTo(BigDecimal.ZERO) > 0
                ? monthlyBudgetSpent.divide(monthlyBudgetLimit, 4, RoundingMode.HALF_UP).doubleValue() * 100.0
                : 0.0;

        // 5. Recent transactions
        List<TransactionResponse> recentTransactions = transactionRepository
                .findTopRecentByUserId(userId, PageRequest.of(0, 5))
                .stream()
                .map(transactionService::mapToResponse)
                .toList();

        // 6. Upcoming recurring payments in the next 14 days
        List<RecurringTransactionResponse> upcomingRecurring = recurringRepository
                .findUpcomingForUser(userId, now, now.plusDays(14))
                .stream()
                .map(r -> RecurringTransactionResponse.builder()
                        .id(r.getId())
                        .accountId(r.getAccount().getId())
                        .accountName(r.getAccount().getName())
                        .categoryId(r.getCategory() != null ? r.getCategory().getId() : null)
                        .categoryName(r.getCategory() != null ? r.getCategory().getName() : "Uncategorized")
                        .type(r.getType())
                        .amount(r.getAmount())
                        .title(r.getTitle())
                        .frequency(r.getFrequency())
                        .nextExecutionDate(r.getNextExecutionDate())
                        .build())
                .toList();

        // 7. Top spending categories this month
        List<Object[]> rawCatSpending = transactionRepository.findCategoryExpenseSummary(userId, startOfMonth, endOfMonth);
        List<DashboardSummaryResponse.CategorySpendingDto> topCategories = new ArrayList<>();
        for (Object[] row : rawCatSpending) {
            Long catId = (Long) row[0];
            String catName = (String) row[1];
            String catColor = (String) row[2];
            BigDecimal amount = (BigDecimal) row[3];
            double pct = currentExpense.compareTo(BigDecimal.ZERO) > 0
                    ? amount.divide(currentExpense, 4, RoundingMode.HALF_UP).doubleValue() * 100.0
                    : 0.0;

            topCategories.add(DashboardSummaryResponse.CategorySpendingDto.builder()
                    .categoryId(catId)
                    .categoryName(catName != null ? catName : "Other")
                    .color(catColor != null ? catColor : "#64748B")
                    .amount(amount)
                    .percentage(pct)
                    .build());
        }

        // 8. 6-Month trend (Income, Expense, Savings)
        List<DashboardSummaryResponse.MonthlyTrendDto> trend = new ArrayList<>();
        DateTimeFormatter monthFmt = DateTimeFormatter.ofPattern("MMM yyyy");
        for (int i = 5; i >= 0; i--) {
            LocalDate mDate = now.minusMonths(i);
            LocalDate mStart = mDate.with(TemporalAdjusters.firstDayOfMonth());
            LocalDate mEnd = mDate.with(TemporalAdjusters.lastDayOfMonth());

            BigDecimal mInc = transactionRepository.sumAmountByUserIdAndTypeAndDateRange(userId, Transaction.TransactionType.INCOME, mStart, mEnd);
            BigDecimal mExp = transactionRepository.sumAmountByUserIdAndTypeAndDateRange(userId, Transaction.TransactionType.EXPENSE, mStart, mEnd);
            BigDecimal mSav = mInc.subtract(mExp);

            trend.add(DashboardSummaryResponse.MonthlyTrendDto.builder()
                    .month(mDate.format(monthFmt))
                    .income(mInc)
                    .expense(mExp)
                    .savings(mSav)
                    .build());
        }

        // 9. Generate rule-based financial insights
        List<String> insights = generateSmartInsights(currentIncome, currentExpense, prevExpense, topCategories, savingsRate);

        return DashboardSummaryResponse.builder()
                .totalBalance(totalBalance)
                .currentMonthIncome(currentIncome)
                .currentMonthExpense(currentExpense)
                .currentMonthSavings(currentSavings)
                .savingsRate(savingsRate)
                .prevMonthIncome(prevIncome)
                .prevMonthExpense(prevExpense)
                .incomeGrowthPercentage(incomeGrowth)
                .expenseGrowthPercentage(expenseGrowth)
                .monthlyBudgetLimit(monthlyBudgetLimit)
                .monthlyBudgetSpent(monthlyBudgetSpent)
                .monthlyBudgetUsagePercentage(budgetUsage)
                .recentTransactions(recentTransactions)
                .upcomingRecurring(upcomingRecurring)
                .topSpendingCategories(topCategories)
                .monthlyExpenseTrend(trend)
                .activeBudgets(activeBudgets)
                .smartInsights(insights)
                .build();
    }

    @Transactional(readOnly = true)
    public FinancialReportResponse getFinancialReport(Long userId, LocalDate startDate, LocalDate endDate) {
        if (startDate == null) startDate = LocalDate.now().with(TemporalAdjusters.firstDayOfYear());
        if (endDate == null) endDate = LocalDate.now();

        BigDecimal totalIncome = transactionRepository.sumAmountByUserIdAndTypeAndDateRange(
                userId, Transaction.TransactionType.INCOME, startDate, endDate);
        BigDecimal totalExpense = transactionRepository.sumAmountByUserIdAndTypeAndDateRange(
                userId, Transaction.TransactionType.EXPENSE, startDate, endDate);
        BigDecimal netSavings = totalIncome.subtract(totalExpense);

        double savingsRate = totalIncome.compareTo(BigDecimal.ZERO) > 0
                ? netSavings.divide(totalIncome, 4, RoundingMode.HALF_UP).doubleValue() * 100.0
                : 0.0;

        long days = Math.max(1, java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate) + 1);
        BigDecimal avgDaily = totalExpense.divide(BigDecimal.valueOf(days), 2, RoundingMode.HALF_UP);

        // Expense categories
        List<Object[]> rawExp = transactionRepository.findCategoryExpenseSummary(userId, startDate, endDate);
        List<DashboardSummaryResponse.CategorySpendingDto> catExpenses = new ArrayList<>();
        for (Object[] row : rawExp) {
            BigDecimal amt = (BigDecimal) row[3];
            double pct = totalExpense.compareTo(BigDecimal.ZERO) > 0
                    ? amt.divide(totalExpense, 4, RoundingMode.HALF_UP).doubleValue() * 100.0
                    : 0.0;
            catExpenses.add(new DashboardSummaryResponse.CategorySpendingDto((Long) row[0], (String) row[1], (String) row[2], amt, pct));
        }

        // Income categories
        List<Object[]> rawInc = transactionRepository.findCategoryIncomeSummary(userId, startDate, endDate);
        List<DashboardSummaryResponse.CategorySpendingDto> catIncomes = new ArrayList<>();
        for (Object[] row : rawInc) {
            BigDecimal amt = (BigDecimal) row[3];
            double pct = totalIncome.compareTo(BigDecimal.ZERO) > 0
                    ? amt.divide(totalIncome, 4, RoundingMode.HALF_UP).doubleValue() * 100.0
                    : 0.0;
            catIncomes.add(new DashboardSummaryResponse.CategorySpendingDto((Long) row[0], (String) row[1], (String) row[2], amt, pct));
        }

        // Highest individual expense
        List<Transaction> allTx = transactionRepository.findByUserIdAndDateRange(userId, startDate, endDate);
        FinancialReportResponse.HighestExpenseDto highestExp = allTx.stream()
                .filter(t -> t.getType() == Transaction.TransactionType.EXPENSE)
                .max(Comparator.comparing(Transaction::getAmount))
                .map(t -> new FinancialReportResponse.HighestExpenseDto(
                        t.getTitle(),
                        t.getAmount(),
                        t.getCategory() != null ? t.getCategory().getName() : "Uncategorized",
                        t.getTransactionDate()
                ))
                .orElse(null);

        List<String> reportInsights = generateReportInsights(totalIncome, totalExpense, savingsRate, catExpenses);

        return FinancialReportResponse.builder()
                .startDate(startDate)
                .endDate(endDate)
                .totalIncome(totalIncome)
                .totalExpense(totalExpense)
                .netSavings(netSavings)
                .savingsRate(savingsRate)
                .averageDailyExpense(avgDaily)
                .highestExpense(highestExp)
                .categoryExpenses(catExpenses)
                .categoryIncomes(catIncomes)
                .ruleBasedInsights(reportInsights)
                .build();
    }

    @Transactional(readOnly = true)
    public byte[] exportTransactionsCsv(Long userId, LocalDate startDate, LocalDate endDate) throws IOException {
        if (startDate == null) startDate = LocalDate.now().minusMonths(3);
        if (endDate == null) endDate = LocalDate.now();

        List<Transaction> transactions = transactionRepository.findByUserIdAndDateRange(userId, startDate, endDate);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (CSVPrinter printer = new CSVPrinter(new OutputStreamWriter(out), CSVFormat.DEFAULT.builder()
                .setHeader("Date", "Title", "Type", "Amount", "Account", "To Account", "Category", "Payment Method", "Notes")
                .build())) {

            for (Transaction tx : transactions) {
                printer.printRecord(
                        tx.getTransactionDate(),
                        tx.getTitle(),
                        tx.getType(),
                        tx.getAmount(),
                        tx.getAccount().getName(),
                        tx.getToAccount() != null ? tx.getToAccount().getName() : "",
                        tx.getCategory() != null ? tx.getCategory().getName() : "",
                        tx.getPaymentMethod(),
                        tx.getNotes() != null ? tx.getNotes() : ""
                );
            }
        }
        return out.toByteArray();
    }

    private List<String> generateSmartInsights(BigDecimal currentIncome,
                                               BigDecimal currentExpense,
                                               BigDecimal prevExpense,
                                               List<DashboardSummaryResponse.CategorySpendingDto> topCategories,
                                               double savingsRate) {
        List<String> insights = new ArrayList<>();

        if (prevExpense.compareTo(BigDecimal.ZERO) > 0) {
            double change = currentExpense.subtract(prevExpense)
                    .divide(prevExpense, 4, RoundingMode.HALF_UP)
                    .doubleValue() * 100.0;
            if (change > 10.0) {
                insights.add("Your spending increased by " + String.format("%.1f", change) + "% compared to last month. Consider reviewing variable expenses.");
            } else if (change < -5.0) {
                insights.add("Great discipline! You have decreased your spending by " + String.format("%.1f", Math.abs(change)) + "% compared to last month.");
            }
        }

        if (savingsRate >= 30.0) {
            insights.add("Excellent financial health! Your current savings rate is " + String.format("%.1f", savingsRate) + "%, above the recommended 20% benchmark.");
        } else if (savingsRate < 10.0 && currentIncome.compareTo(BigDecimal.ZERO) > 0) {
            insights.add("Your savings rate is currently " + String.format("%.1f", savingsRate) + "%. Aim to set aside at least 15-20% into savings or emergency funds.");
        }

        if (!topCategories.isEmpty()) {
            DashboardSummaryResponse.CategorySpendingDto top1 = topCategories.get(0);
            insights.add(top1.getCategoryName() + " is your highest spending category, representing " + String.format("%.1f", top1.getPercentage()) + "% of all expenses.");
            if (topCategories.size() > 1) {
                DashboardSummaryResponse.CategorySpendingDto top2 = topCategories.get(1);
                insights.add(top2.getCategoryName() + " is your second-highest expense category at ₹" + top2.getAmount() + ".");
            }
        }

        if (insights.isEmpty()) {
            insights.add("Keep logging your transactions to receive personalized rule-based financial insights and optimization tips.");
        }

        return insights;
    }

    private List<String> generateReportInsights(BigDecimal income, BigDecimal expense, double savingsRate, List<DashboardSummaryResponse.CategorySpendingDto> categories) {
        List<String> insights = new ArrayList<>();
        if (expense.compareTo(income) > 0) {
            insights.add("Warning: Total expenses exceed total income during this selected period. Net deficit: ₹" + expense.subtract(income) + ".");
        } else {
            insights.add("Positive cashflow observed. Total net savings achieved: ₹" + income.subtract(expense) + ".");
        }
        if (!categories.isEmpty()) {
            insights.add("Top spending driver: " + categories.get(0).getCategoryName() + " (₹" + categories.get(0).getAmount() + ").");
        }
        return insights;
    }

    private double calculatePercentageChange(BigDecimal prev, BigDecimal current) {
        if (prev == null || prev.compareTo(BigDecimal.ZERO) == 0) return 0.0;
        return current.subtract(prev)
                .divide(prev, 4, RoundingMode.HALF_UP)
                .doubleValue() * 100.0;
    }
}
