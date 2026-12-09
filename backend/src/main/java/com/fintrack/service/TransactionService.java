package com.fintrack.service;

import com.fintrack.dto.transaction.TransactionRequest;
import com.fintrack.dto.transaction.TransactionResponse;
import com.fintrack.dto.transaction.TransactionSummaryResponse;
import com.fintrack.entity.Account;
import com.fintrack.entity.Category;
import com.fintrack.entity.Transaction;
import com.fintrack.entity.User;
import com.fintrack.exception.BadRequestException;
import com.fintrack.exception.ResourceNotFoundException;
import com.fintrack.repository.AccountRepository;
import com.fintrack.repository.CategoryRepository;
import com.fintrack.repository.TransactionRepository;
import com.fintrack.repository.UserRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class TransactionService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("transactionDate", "amount", "title", "createdAt", "id");

    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final BudgetService budgetService;

    @PersistenceContext
    private EntityManager entityManager;

    @Transactional
    public TransactionResponse createTransaction(Long userId, TransactionRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Account sourceAccount = accountRepository.findByIdAndUserId(request.getAccountId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Source account not found"));
        if (!sourceAccount.isActive()) {
            throw new BadRequestException("Source account '" + sourceAccount.getName() + "' is inactive");
        }

        Account destAccount = resolveDestinationAccount(userId, request);
        Category category = resolveAndValidateCategory(userId, request.getCategoryId(), request.getType());

        validateSufficientBalance(sourceAccount, request.getType(), request.getAmount());

        // Apply balance update
        applyBalanceChange(sourceAccount, destAccount, request.getType(), request.getAmount(), false);

        Transaction transaction = Transaction.builder()
                .user(user)
                .account(sourceAccount)
                .toAccount(destAccount)
                .category(category)
                .type(request.getType())
                .amount(request.getAmount())
                .transactionDate(request.getTransactionDate())
                .title(request.getTitle().trim())
                .description(request.getDescription())
                .paymentMethod(request.getPaymentMethod() != null ? request.getPaymentMethod() : Transaction.PaymentMethod.ONLINE)
                .receiptUrl(request.getReceiptUrl())
                .notes(request.getNotes())
                .build();

        Transaction saved = transactionRepository.save(transaction);
        transactionRepository.flush();

        // Check budget thresholds if it was an expense
        if (request.getType() == Transaction.TransactionType.EXPENSE) {
            budgetService.checkBudgetsOnExpense(userId, request.getAmount(), request.getTransactionDate(), category);
        }

        return mapToResponse(saved);
    }

    @Transactional
    public TransactionResponse updateTransaction(Long userId, Long transactionId, TransactionRequest request) {
        Transaction tx = transactionRepository.findByIdAndUserId(transactionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found"));

        Transaction.TransactionType oldType = tx.getType();
        LocalDate oldDate = tx.getTransactionDate();
        Category oldCategory = tx.getCategory();

        // 1. Revert previous balances
        revertBalanceChange(tx.getAccount(), tx.getToAccount(), tx.getType(), tx.getAmount());

        // 2. Fetch updated accounts
        Account sourceAccount = accountRepository.findByIdAndUserId(request.getAccountId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Source account not found"));
        if (!sourceAccount.isActive()) {
            throw new BadRequestException("Source account '" + sourceAccount.getName() + "' is inactive");
        }

        Account destAccount = resolveDestinationAccount(userId, request);
        Category category = resolveAndValidateCategory(userId, request.getCategoryId(), request.getType());

        validateSufficientBalance(sourceAccount, request.getType(), request.getAmount());

        // 3. Apply new balance changes
        applyBalanceChange(sourceAccount, destAccount, request.getType(), request.getAmount(), false);

        // 4. Update transaction entity
        tx.setAccount(sourceAccount);
        tx.setToAccount(destAccount);
        tx.setCategory(category);
        tx.setType(request.getType());
        tx.setAmount(request.getAmount());
        tx.setTransactionDate(request.getTransactionDate());
        tx.setTitle(request.getTitle().trim());
        tx.setDescription(request.getDescription());
        tx.setPaymentMethod(request.getPaymentMethod() != null ? request.getPaymentMethod() : Transaction.PaymentMethod.ONLINE);
        tx.setReceiptUrl(request.getReceiptUrl());
        tx.setNotes(request.getNotes());

        Transaction updated = transactionRepository.save(tx);
        transactionRepository.flush();

        if (oldType == Transaction.TransactionType.EXPENSE) {
            budgetService.syncBudgetsAfterExpenseChange(userId, oldDate, oldCategory);
        }
        if (request.getType() == Transaction.TransactionType.EXPENSE) {
            budgetService.syncBudgetsAfterExpenseChange(userId, request.getTransactionDate(), category);
        }

        return mapToResponse(updated);
    }

    @Transactional
    public void deleteTransaction(Long userId, Long transactionId) {
        Transaction tx = transactionRepository.findByIdAndUserId(transactionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found"));

        Transaction.TransactionType oldType = tx.getType();
        LocalDate oldDate = tx.getTransactionDate();
        Category oldCategory = tx.getCategory();

        // Revert balance change
        revertBalanceChange(tx.getAccount(), tx.getToAccount(), tx.getType(), tx.getAmount());

        transactionRepository.delete(tx);
        transactionRepository.flush();

        if (oldType == Transaction.TransactionType.EXPENSE) {
            budgetService.syncBudgetsAfterExpenseChange(userId, oldDate, oldCategory);
        }
    }

    @Transactional(readOnly = true)
    public TransactionResponse getTransaction(Long userId, Long transactionId) {
        Transaction tx = transactionRepository.findByIdAndUserId(transactionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found"));
        return mapToResponse(tx);
    }

    @Transactional(readOnly = true)
    public Page<TransactionResponse> getTransactions(Long userId,
                                                    Transaction.TransactionType type,
                                                    Long categoryId,
                                                    Long accountId,
                                                    LocalDate startDate,
                                                    LocalDate endDate,
                                                    String search,
                                                    int page,
                                                    int size,
                                                    String sortBy,
                                                    String sortDir) {
        String safeSortBy = (sortBy != null && ALLOWED_SORT_FIELDS.contains(sortBy)) ? sortBy : "transactionDate";
        Sort.Direction direction = "ASC".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Sort sort = Sort.by(direction, safeSortBy);
        if (!"id".equals(safeSortBy)) {
            sort = sort.and(Sort.by(Sort.Direction.DESC, "id"));
        }

        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize, sort);

        Specification<Transaction> spec = (root, query, cb) ->
                buildFilterPredicate(root, cb, userId, type, categoryId, accountId, startDate, endDate, search);

        return transactionRepository.findAll(spec, pageable).map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public TransactionSummaryResponse getTransactionSummary(Long userId,
                                                            Transaction.TransactionType type,
                                                            Long categoryId,
                                                            Long accountId,
                                                            LocalDate startDate,
                                                            LocalDate endDate,
                                                            String search) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Object[]> query = cb.createQuery(Object[].class);
        Root<Transaction> root = query.from(Transaction.class);

        Predicate filter = buildFilterPredicate(root, cb, userId, type, categoryId, accountId, startDate, endDate, search);
        query.multiselect(
                cb.coalesce(cb.sum(root.get("amount")), BigDecimal.ZERO),
                cb.count(root.get("id"))
        ).where(filter);

        Object[] row = entityManager.createQuery(query).getSingleResult();
        BigDecimal totalAmount = row[0] != null ? (BigDecimal) row[0] : BigDecimal.ZERO;
        long count = row[1] != null ? ((Number) row[1]).longValue() : 0L;

        return TransactionSummaryResponse.builder()
                .totalAmount(totalAmount)
                .count(count)
                .build();
    }

    private Predicate buildFilterPredicate(Root<Transaction> root,
                                           CriteriaBuilder cb,
                                           Long userId,
                                           Transaction.TransactionType type,
                                           Long categoryId,
                                           Long accountId,
                                           LocalDate startDate,
                                           LocalDate endDate,
                                           String search) {
        List<Predicate> predicates = new ArrayList<>();
        predicates.add(cb.equal(root.get("user").get("id"), userId));

        if (type != null) {
            predicates.add(cb.equal(root.get("type"), type));
        }
        if (categoryId != null) {
            predicates.add(cb.equal(root.join("category", JoinType.LEFT).get("id"), categoryId));
        }
        if (accountId != null) {
            predicates.add(cb.or(
                    cb.equal(root.get("account").get("id"), accountId),
                    cb.equal(root.join("toAccount", JoinType.LEFT).get("id"), accountId)
            ));
        }
        if (startDate != null) {
            predicates.add(cb.greaterThanOrEqualTo(root.get("transactionDate"), startDate));
        }
        if (endDate != null) {
            predicates.add(cb.lessThanOrEqualTo(root.get("transactionDate"), endDate));
        }
        if (search != null && !search.trim().isEmpty()) {
            String searchPattern = "%" + search.trim().toLowerCase() + "%";
            predicates.add(cb.or(
                    cb.like(cb.lower(cb.coalesce(root.get("title"), "")), searchPattern),
                    cb.like(cb.lower(cb.coalesce(root.get("description"), "")), searchPattern),
                    cb.like(cb.lower(cb.coalesce(root.get("notes"), "")), searchPattern)
            ));
        }

        return cb.and(predicates.toArray(new Predicate[0]));
    }

    private Account resolveDestinationAccount(Long userId, TransactionRequest request) {
        if (request.getType() != Transaction.TransactionType.TRANSFER) {
            return null;
        }
        if (request.getToAccountId() == null) {
            throw new BadRequestException("Destination account is required for transfers");
        }
        if (request.getAccountId().equals(request.getToAccountId())) {
            throw new BadRequestException("Cannot transfer to the same account");
        }
        Account destAccount = accountRepository.findByIdAndUserId(request.getToAccountId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Destination account not found"));
        if (!destAccount.isActive()) {
            throw new BadRequestException("Destination account '" + destAccount.getName() + "' is inactive");
        }
        return destAccount;
    }

    private Category resolveAndValidateCategory(Long userId, Long categoryId, Transaction.TransactionType txType) {
        if (txType == Transaction.TransactionType.TRANSFER || categoryId == null) {
            return null;
        }
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
        if (category.getUser() != null && !category.getUser().getId().equals(userId)) {
            throw new ResourceNotFoundException("Category not found");
        }
        if (txType == Transaction.TransactionType.EXPENSE && category.getType() != Category.CategoryType.EXPENSE) {
            throw new BadRequestException("Selected category '" + category.getName() + "' is not an expense category");
        }
        if (txType == Transaction.TransactionType.INCOME && category.getType() != Category.CategoryType.INCOME) {
            throw new BadRequestException("Selected category '" + category.getName() + "' is not an income category");
        }
        return category;
    }

    private void validateSufficientBalance(Account sourceAccount, Transaction.TransactionType type, BigDecimal amount) {
        if ((type == Transaction.TransactionType.EXPENSE || type == Transaction.TransactionType.TRANSFER)
                && sourceAccount.getType() != Account.AccountType.CREDIT_CARD
                && sourceAccount.getBalance().compareTo(amount) < 0) {
            throw new BadRequestException(
                    "Insufficient balance in " + sourceAccount.getName() + " (available: ₹" + sourceAccount.getBalance() + ")"
            );
        }
    }

    private void applyBalanceChange(Account source, Account dest, Transaction.TransactionType type, BigDecimal amount, boolean isRevert) {
        BigDecimal factor = isRevert ? BigDecimal.valueOf(-1) : BigDecimal.ONE;
        BigDecimal delta = amount.multiply(factor);

        if (type == Transaction.TransactionType.INCOME) {
            source.setBalance(source.getBalance().add(delta));
        } else if (type == Transaction.TransactionType.EXPENSE) {
            source.setBalance(source.getBalance().subtract(delta));
        } else if (type == Transaction.TransactionType.TRANSFER) {
            source.setBalance(source.getBalance().subtract(delta));
            if (dest != null) {
                dest.setBalance(dest.getBalance().add(delta));
                accountRepository.save(dest);
            }
        }
        accountRepository.save(source);
    }

    private void revertBalanceChange(Account source, Account dest, Transaction.TransactionType type, BigDecimal amount) {
        applyBalanceChange(source, dest, type, amount, true);
    }

    public TransactionResponse mapToResponse(Transaction tx) {
        return TransactionResponse.builder()
                .id(tx.getId())
                .accountId(tx.getAccount().getId())
                .accountName(tx.getAccount().getName())
                .toAccountId(tx.getToAccount() != null ? tx.getToAccount().getId() : null)
                .toAccountName(tx.getToAccount() != null ? tx.getToAccount().getName() : null)
                .categoryId(tx.getCategory() != null ? tx.getCategory().getId() : null)
                .categoryName(tx.getCategory() != null ? tx.getCategory().getName() : (tx.getType() == Transaction.TransactionType.TRANSFER ? "Transfer" : "Uncategorized"))
                .categoryIcon(tx.getCategory() != null ? tx.getCategory().getIcon() : "shuffle")
                .categoryColor(tx.getCategory() != null ? tx.getCategory().getColor() : "#64748B")
                .type(tx.getType())
                .amount(tx.getAmount())
                .transactionDate(tx.getTransactionDate())
                .title(tx.getTitle())
                .description(tx.getDescription())
                .paymentMethod(tx.getPaymentMethod())
                .receiptUrl(tx.getReceiptUrl())
                .notes(tx.getNotes())
                .createdAt(tx.getCreatedAt())
                .build();
    }
}
