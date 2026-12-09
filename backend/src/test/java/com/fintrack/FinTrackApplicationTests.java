package com.fintrack;

import com.fintrack.dto.auth.RegisterRequest;
import com.fintrack.dto.budget.BudgetRequest;
import com.fintrack.dto.transaction.TransactionRequest;
import com.fintrack.dto.transaction.TransactionResponse;
import com.fintrack.dto.transaction.TransactionSummaryResponse;
import com.fintrack.entity.Account;
import com.fintrack.entity.Budget;
import com.fintrack.entity.Category;
import com.fintrack.entity.Transaction;
import com.fintrack.exception.BadRequestException;
import com.fintrack.repository.AccountRepository;
import com.fintrack.repository.BudgetRepository;
import com.fintrack.repository.CategoryRepository;
import com.fintrack.repository.NotificationRepository;
import com.fintrack.repository.UserRepository;
import com.fintrack.service.AnalyticsService;
import com.fintrack.service.AuthService;
import com.fintrack.service.BudgetService;
import com.fintrack.service.CategoryService;
import com.fintrack.service.TransactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class FinTrackApplicationTests {

    @Autowired
    private AuthService authService;

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private BudgetService budgetService;

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private AnalyticsService analyticsService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private BudgetRepository budgetRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private UserRepository userRepository;

    private Long testUserId;
    private Long primaryAccountId;
    private Long cashAccountId;
    private Category expenseCategory;
    private Category incomeCategory;

    @BeforeEach
    void setUp() {
        RegisterRequest register = new RegisterRequest();
        register.setFullName("Arjun Verma");
        register.setEmail("arjun" + System.nanoTime() + "@example.com");
        register.setPassword("Password123!");
        register.setCurrency("INR");

        var authResp = authService.register(register);
        testUserId = authResp.getId();

        List<Account> accounts = accountRepository.findByUserIdOrderByNameAsc(testUserId);
        assertFalse(accounts.isEmpty());
        primaryAccountId = accounts.stream()
                .filter(a -> "Primary Bank".equals(a.getName()))
                .findFirst()
                .orElse(accounts.get(0))
                .getId();
        cashAccountId = accounts.stream()
                .filter(a -> "Cash Wallet".equals(a.getName()))
                .findFirst()
                .orElse(accounts.get(1))
                .getId();

        expenseCategory = categoryService.createCategory(testUserId, "Food & Dining", Category.CategoryType.EXPENSE, "utensils", "#EF4444");
        incomeCategory = categoryService.createCategory(testUserId, "Salary", Category.CategoryType.INCOME, "briefcase", "#10B981");
    }

    @Test
    @DisplayName("Verify User Registration and Default Account Seeding")
    void testUserRegistration() {
        assertTrue(userRepository.findById(testUserId).isPresent());
        List<Account> accounts = accountRepository.findByUserIdOrderByNameAsc(testUserId);
        assertEquals(3, accounts.size(), "User should have 3 default accounts: Bank, Cash, and UPI");
    }

    @Test
    @DisplayName("Verify Income and Expense Financial Balance Update")
    void testIncomeAndExpenseTransaction() {
        Account before = accountRepository.findById(primaryAccountId).orElseThrow();
        BigDecimal initialBal = before.getBalance();

        // 1. Add Income
        TransactionRequest incReq = new TransactionRequest();
        incReq.setAccountId(primaryAccountId);
        incReq.setCategoryId(incomeCategory.getId());
        incReq.setType(Transaction.TransactionType.INCOME);
        incReq.setAmount(new BigDecimal("15000.00"));
        incReq.setTransactionDate(LocalDate.now());
        incReq.setTitle("Freelance Payment");
        transactionService.createTransaction(testUserId, incReq);

        Account afterInc = accountRepository.findById(primaryAccountId).orElseThrow();
        BigDecimal balanceAfterIncome = afterInc.getBalance();
        assertEquals(0, initialBal.add(new BigDecimal("15000.00")).compareTo(balanceAfterIncome));

        // 2. Add Expense
        TransactionRequest expReq = new TransactionRequest();
        expReq.setAccountId(primaryAccountId);
        expReq.setCategoryId(expenseCategory.getId());
        expReq.setType(Transaction.TransactionType.EXPENSE);
        expReq.setAmount(new BigDecimal("4500.00"));
        expReq.setTransactionDate(LocalDate.now());
        expReq.setTitle("Grocery Run");
        transactionService.createTransaction(testUserId, expReq);

        Account afterExp = accountRepository.findById(primaryAccountId).orElseThrow();
        assertEquals(0, balanceAfterIncome.subtract(new BigDecimal("4500.00")).compareTo(afterExp.getBalance()));
    }

    @Test
    @DisplayName("Verify Atomic Account Transfer")
    void testAtomicAccountTransfer() {
        Account srcBefore = accountRepository.findById(primaryAccountId).orElseThrow();
        Account dstBefore = accountRepository.findById(cashAccountId).orElseThrow();

        BigDecimal srcBeforeBalance = srcBefore.getBalance();
        BigDecimal dstBeforeBalance = dstBefore.getBalance();
        BigDecimal transferAmount = new BigDecimal("2000.00");

        TransactionRequest transferReq = new TransactionRequest();
        transferReq.setAccountId(primaryAccountId);
        transferReq.setToAccountId(cashAccountId);
        transferReq.setType(Transaction.TransactionType.TRANSFER);
        transferReq.setAmount(transferAmount);
        transferReq.setTransactionDate(LocalDate.now());
        transferReq.setTitle("ATM Cash Withdrawal");

        transactionService.createTransaction(testUserId, transferReq);

        Account srcAfter = accountRepository.findById(primaryAccountId).orElseThrow();
        Account dstAfter = accountRepository.findById(cashAccountId).orElseThrow();

        assertEquals(0, srcBeforeBalance.subtract(transferAmount).compareTo(srcAfter.getBalance()));
        assertEquals(0, dstBeforeBalance.add(transferAmount).compareTo(dstAfter.getBalance()));
    }

    @Test
    @DisplayName("Verify Expense Filtering by Type, User Isolation, Account, Category, and Search")
    void testTransactionFilteringAndUserIsolation() {
        // Create second user with their own expense
        RegisterRequest otherReg = new RegisterRequest();
        otherReg.setFullName("Other User");
        otherReg.setEmail("other" + System.nanoTime() + "@example.com");
        otherReg.setPassword("Password123!");
        otherReg.setCurrency("INR");
        var otherAuth = authService.register(otherReg);
        Long otherUserId = otherAuth.getId();
        Long otherAccId = accountRepository.findByUserIdOrderByNameAsc(otherUserId).get(0).getId();

        TransactionRequest otherExp = new TransactionRequest();
        otherExp.setAccountId(otherAccId);
        otherExp.setType(Transaction.TransactionType.EXPENSE);
        otherExp.setAmount(new BigDecimal("999.00"));
        otherExp.setTransactionDate(LocalDate.now());
        otherExp.setTitle("Other User Expense");
        transactionService.createTransaction(otherUserId, otherExp);

        // Create income and expense for testUser
        TransactionRequest incReq = new TransactionRequest();
        incReq.setAccountId(cashAccountId);
        incReq.setCategoryId(incomeCategory.getId());
        incReq.setType(Transaction.TransactionType.INCOME);
        incReq.setAmount(new BigDecimal("5000.00"));
        incReq.setTransactionDate(LocalDate.now());
        incReq.setTitle("Pocket Money");
        transactionService.createTransaction(testUserId, incReq);

        TransactionRequest expReq = new TransactionRequest();
        expReq.setAccountId(primaryAccountId);
        expReq.setCategoryId(expenseCategory.getId());
        expReq.setType(Transaction.TransactionType.EXPENSE);
        expReq.setAmount(new BigDecimal("1250.00"));
        expReq.setTransactionDate(LocalDate.now());
        expReq.setTitle("Lunch at Cafe");
        transactionService.createTransaction(testUserId, expReq);

        // Query EXPENSE for testUser -> must NOT include INCOME or other user's EXPENSE
        Page<TransactionResponse> expensesPage = transactionService.getTransactions(
                testUserId, Transaction.TransactionType.EXPENSE, null, null, null, null, null, 0, 50, "transactionDate", "DESC");
        assertEquals(1, expensesPage.getTotalElements());
        assertEquals("Lunch at Cafe", expensesPage.getContent().get(0).getTitle());

        // Filter by accountId (must still match EXPENSE where toAccount is null)
        Page<TransactionResponse> accountFiltered = transactionService.getTransactions(
                testUserId, Transaction.TransactionType.EXPENSE, null, primaryAccountId, null, null, "cafe", 0, 50, "transactionDate", "DESC");
        assertEquals(1, accountFiltered.getTotalElements());

        // Summary must reflect exact filtered total
        TransactionSummaryResponse summary = transactionService.getTransactionSummary(
                testUserId, Transaction.TransactionType.EXPENSE, null, null, null, null, null);
        assertEquals(1L, summary.getCount());
        assertEquals(0, new BigDecimal("1250.00").compareTo(summary.getTotalAmount()));
    }

    @Test
    @DisplayName("Verify Insufficient Balance & Category Type Validation on Expenses")
    void testExpenseValidations() {
        // Cash wallet starts at 5000.00; trying to spend 6000.00 should fail
        TransactionRequest overdraft = new TransactionRequest();
        overdraft.setAccountId(cashAccountId);
        overdraft.setCategoryId(expenseCategory.getId());
        overdraft.setType(Transaction.TransactionType.EXPENSE);
        overdraft.setAmount(new BigDecimal("6000.00"));
        overdraft.setTransactionDate(LocalDate.now());
        overdraft.setTitle("Expensive Purchase");

        assertThrows(BadRequestException.class, () -> transactionService.createTransaction(testUserId, overdraft));

        // Using an INCOME category on an EXPENSE should fail
        TransactionRequest wrongCat = new TransactionRequest();
        wrongCat.setAccountId(primaryAccountId);
        wrongCat.setCategoryId(incomeCategory.getId());
        wrongCat.setType(Transaction.TransactionType.EXPENSE);
        wrongCat.setAmount(new BigDecimal("200.00"));
        wrongCat.setTransactionDate(LocalDate.now());
        wrongCat.setTitle("Mismatched Category");

        assertThrows(BadRequestException.class, () -> transactionService.createTransaction(testUserId, wrongCat));
    }

    @Test
    @DisplayName("Verify Expense Edit, Delete, Balance Restore, and Budget Threshold Sync")
    void testExpenseEditDeleteAndBudgetSync() {
        LocalDate today = LocalDate.now();
        BudgetRequest budgetReq = new BudgetRequest();
        budgetReq.setName("Food Budget");
        budgetReq.setCategoryId(expenseCategory.getId());
        budgetReq.setAmount(new BigDecimal("1000.00"));
        budgetReq.setStartDate(today.withDayOfMonth(1));
        budgetReq.setEndDate(today.withDayOfMonth(today.lengthOfMonth()));
        var budgetResp = budgetService.createBudget(testUserId, budgetReq);

        // 1. Spend 800 -> crosses 75% threshold
        TransactionRequest expReq = new TransactionRequest();
        expReq.setAccountId(cashAccountId);
        expReq.setCategoryId(expenseCategory.getId());
        expReq.setType(Transaction.TransactionType.EXPENSE);
        expReq.setAmount(new BigDecimal("800.00"));
        expReq.setTransactionDate(today);
        expReq.setTitle("Dinner");
        TransactionResponse created = transactionService.createTransaction(testUserId, expReq);

        Budget budget = budgetRepository.findById(budgetResp.getId()).orElseThrow();
        assertTrue(budget.isNotified75());
        assertFalse(budget.isNotified90());
        assertEquals(1, notificationRepository.countByUserIdAndReadFalse(testUserId));

        // 2. Edit expense to 1200 -> exceeds 100% and updates percentageSpent (>100%, not capped)
        expReq.setAmount(new BigDecimal("1200.00"));
        transactionService.updateTransaction(testUserId, created.getId(), expReq);

        Account cashAfterEdit = accountRepository.findById(cashAccountId).orElseThrow();
        assertEquals(0, new BigDecimal("3800.00").compareTo(cashAfterEdit.getBalance()));

        var updatedBudgetStatus = budgetService.getUserBudgets(testUserId).get(0);
        assertEquals("EXCEEDED", updatedBudgetStatus.getStatus());
        assertEquals(120.0, updatedBudgetStatus.getPercentageSpent(), 0.1);

        // 3. Delete expense -> restores full 5000.00 balance and resets budget threshold flags
        transactionService.deleteTransaction(testUserId, created.getId());
        Account cashAfterDelete = accountRepository.findById(cashAccountId).orElseThrow();
        assertEquals(0, new BigDecimal("5000.00").compareTo(cashAfterDelete.getBalance()));

        Budget budgetAfterDelete = budgetRepository.findById(budgetResp.getId()).orElseThrow();
        assertFalse(budgetAfterDelete.isNotified75());
        assertFalse(budgetAfterDelete.isNotified90());
        assertFalse(budgetAfterDelete.isNotified100());
    }

    @Test
    @DisplayName("Verify Uncategorized Expenses Appear in Dashboard Analytics")
    void testUncategorizedExpenseAnalytics() {
        TransactionRequest expReq = new TransactionRequest();
        expReq.setAccountId(primaryAccountId);
        expReq.setCategoryId(null);
        expReq.setType(Transaction.TransactionType.EXPENSE);
        expReq.setAmount(new BigDecimal("750.00"));
        expReq.setTransactionDate(LocalDate.now());
        expReq.setTitle("Misc Spend");
        transactionService.createTransaction(testUserId, expReq);

        var summary = analyticsService.getDashboardSummary(testUserId);
        assertEquals(0, new BigDecimal("750.00").compareTo(summary.getCurrentMonthExpense()));
        assertFalse(summary.getTopSpendingCategories().isEmpty());
        assertEquals("Uncategorized", summary.getTopSpendingCategories().get(0).getCategoryName());
    }
}
