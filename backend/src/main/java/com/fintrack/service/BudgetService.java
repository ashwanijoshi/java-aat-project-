package com.fintrack.service;

import com.fintrack.dto.budget.BudgetRequest;
import com.fintrack.dto.budget.BudgetResponse;
import com.fintrack.entity.Budget;
import com.fintrack.entity.Category;
import com.fintrack.entity.Notification;
import com.fintrack.entity.User;
import com.fintrack.exception.ResourceNotFoundException;
import com.fintrack.repository.BudgetRepository;
import com.fintrack.repository.CategoryRepository;
import com.fintrack.repository.TransactionRepository;
import com.fintrack.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final TransactionRepository transactionRepository;
    @Lazy
    private final NotificationService notificationService;

    @Transactional(readOnly = true)
    public List<BudgetResponse> getUserBudgets(Long userId) {
        return budgetRepository.findByUserIdOrderByStartDateDesc(userId)
                .stream()
                .map(this::calculateBudgetStatus)
                .collect(Collectors.toList());
    }

    @Transactional
    public BudgetResponse createBudget(Long userId, BudgetRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Category category = null;
        if (request.getCategoryId() != null) {
            category = categoryRepository.findById(request.getCategoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
        }

        Budget budget = Budget.builder()
                .user(user)
                .category(category)
                .name(request.getName().trim())
                .amount(request.getAmount())
                .period(request.getPeriod() != null ? request.getPeriod() : Budget.BudgetPeriod.MONTHLY)
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .build();

        return calculateBudgetStatus(budgetRepository.save(budget));
    }

    @Transactional
    public BudgetResponse updateBudget(Long userId, Long budgetId, BudgetRequest request) {
        Budget budget = budgetRepository.findByIdAndUserId(budgetId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Budget not found"));

        Category category = null;
        if (request.getCategoryId() != null) {
            category = categoryRepository.findById(request.getCategoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
        }

        budget.setName(request.getName().trim());
        budget.setCategory(category);
        budget.setAmount(request.getAmount());
        budget.setPeriod(request.getPeriod());
        budget.setStartDate(request.getStartDate());
        budget.setEndDate(request.getEndDate());

        return calculateBudgetStatus(budgetRepository.save(budget));
    }

    @Transactional
    public void deleteBudget(Long userId, Long budgetId) {
        Budget budget = budgetRepository.findByIdAndUserId(budgetId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Budget not found"));
        budgetRepository.delete(budget);
    }

    @Transactional
    public void checkBudgetsOnExpense(Long userId, BigDecimal expenseAmount, LocalDate txDate, Category category) {
        List<Budget> activeBudgets = budgetRepository.findActiveBudgets(userId, txDate);
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) return;

        for (Budget b : activeBudgets) {
            // Match overall budget (category is null) or specific category
            if (b.getCategory() == null || (category != null && b.getCategory().getId().equals(category.getId()))) {
                BigDecimal totalSpent;
                if (b.getCategory() == null) {
                    totalSpent = transactionRepository.sumAmountByUserIdAndTypeAndDateRange(
                            userId, com.fintrack.entity.Transaction.TransactionType.EXPENSE, b.getStartDate(), b.getEndDate());
                } else {
                    totalSpent = transactionRepository.sumExpenseByCategoryAndDateRange(
                            userId, b.getCategory().getId(), b.getStartDate(), b.getEndDate());
                }

                if (b.getAmount().compareTo(BigDecimal.ZERO) > 0) {
                    double percentage = totalSpent.divide(b.getAmount(), 4, RoundingMode.HALF_UP).doubleValue() * 100.0;

                    if (percentage >= 100.0 && !b.isNotified100()) {
                        b.setNotified100(true);
                        notificationService.createNotification(
                                user,
                                "Budget Exceeded: " + b.getName(),
                                "You have exceeded 100% of your budget for " + b.getName() + ". Total spent: ₹" + totalSpent,
                                Notification.NotificationType.BUDGET_EXCEEDED,
                                "/budgets"
                        );
                        budgetRepository.save(b);
                    } else if (percentage >= 90.0 && !b.isNotified90() && !b.isNotified100()) {
                        b.setNotified90(true);
                        notificationService.createNotification(
                                user,
                                "Budget Warning (90%): " + b.getName(),
                                "You have reached 90% of your budget for " + b.getName() + " (" + String.format("%.1f", percentage) + "%).",
                                Notification.NotificationType.BUDGET_WARNING,
                                "/budgets"
                        );
                        budgetRepository.save(b);
                    } else if (percentage >= 75.0 && !b.isNotified75() && !b.isNotified90() && !b.isNotified100()) {
                        b.setNotified75(true);
                        notificationService.createNotification(
                                user,
                                "Budget Warning (75%): " + b.getName(),
                                "You have used 75% of your budget for " + b.getName() + " (" + String.format("%.1f", percentage) + "%).",
                                Notification.NotificationType.BUDGET_WARNING,
                                "/budgets"
                        );
                        budgetRepository.save(b);
                    }
                }
            }
        }
    }

    public BudgetResponse calculateBudgetStatus(Budget budget) {
        BigDecimal spent;
        if (budget.getCategory() == null) {
            spent = transactionRepository.sumAmountByUserIdAndTypeAndDateRange(
                    budget.getUser().getId(),
                    com.fintrack.entity.Transaction.TransactionType.EXPENSE,
                    budget.getStartDate(),
                    budget.getEndDate()
            );
        } else {
            spent = transactionRepository.sumExpenseByCategoryAndDateRange(
                    budget.getUser().getId(),
                    budget.getCategory().getId(),
                    budget.getStartDate(),
                    budget.getEndDate()
            );
        }

        BigDecimal remaining = budget.getAmount().subtract(spent);
        double percentage = budget.getAmount().compareTo(BigDecimal.ZERO) > 0
                ? spent.divide(budget.getAmount(), 4, RoundingMode.HALF_UP).doubleValue() * 100.0
                : 0.0;

        String status = "NORMAL";
        if (percentage >= 100.0) status = "EXCEEDED";
        else if (percentage >= 90.0) status = "WARNING_90";
        else if (percentage >= 75.0) status = "WARNING_75";

        return BudgetResponse.builder()
                .id(budget.getId())
                .categoryId(budget.getCategory() != null ? budget.getCategory().getId() : null)
                .categoryName(budget.getCategory() != null ? budget.getCategory().getName() : "All Expenses")
                .categoryColor(budget.getCategory() != null ? budget.getCategory().getColor() : "#4F46E5")
                .categoryIcon(budget.getCategory() != null ? budget.getCategory().getIcon() : "pie-chart")
                .name(budget.getName())
                .amount(budget.getAmount())
                .spent(spent)
                .remaining(remaining)
                .percentageSpent(Math.min(percentage, 100.0)) // Cap visual progress bar or indicate overspend
                .period(budget.getPeriod())
                .startDate(budget.getStartDate())
                .endDate(budget.getEndDate())
                .status(status)
                .build();
    }
}
