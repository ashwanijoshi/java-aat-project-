package com.fintrack;

import com.fintrack.dto.auth.RegisterRequest;
import com.fintrack.dto.transaction.TransactionRequest;
import com.fintrack.entity.Account;
import com.fintrack.entity.Transaction;
import com.fintrack.repository.AccountRepository;
import com.fintrack.repository.UserRepository;
import com.fintrack.service.AccountService;
import com.fintrack.service.AuthService;
import com.fintrack.service.BudgetService;
import com.fintrack.service.TransactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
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
    private AccountRepository accountRepository;

    @Autowired
    private UserRepository userRepository;

    private Long testUserId;
    private Long primaryAccountId;
    private Long cashAccountId;

    @BeforeEach
    void setUp() {
        RegisterRequest register = new RegisterRequest();
        register.setFullName("Arjun Verma");
        register.setEmail("arjun" + System.currentTimeMillis() + "@example.com");
        register.setPassword("Password123!");
        register.setCurrency("INR");

        var authResp = authService.register(register);
        testUserId = authResp.getId();

        List<Account> accounts = accountRepository.findByUserIdOrderByNameAsc(testUserId);
        assertFalse(accounts.isEmpty());
        primaryAccountId = accounts.get(0).getId();
        cashAccountId = accounts.get(1).getId();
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
}
