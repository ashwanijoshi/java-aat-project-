package com.fintrack.service;

import com.fintrack.dto.transaction.TransactionRequest;
import com.fintrack.dto.transaction.TransactionResponse;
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
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final BudgetService budgetService;

    @Transactional
    public TransactionResponse createTransaction(Long userId, TransactionRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Account sourceAccount = accountRepository.findByIdAndUserId(request.getAccountId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Source account not found"));

        Account destAccount = null;
        if (request.getType() == Transaction.TransactionType.TRANSFER) {
            if (request.getToAccountId() == null) {
                throw new BadRequestException("Destination account is required for transfers");
            }
            if (request.getAccountId().equals(request.getToAccountId())) {
                throw new BadRequestException("Cannot transfer to the same account");
            }
            destAccount = accountRepository.findByIdAndUserId(request.getToAccountId(), userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Destination account not found"));
        }

        Category category = null;
        if (request.getCategoryId() != null) {
            category = categoryRepository.findById(request.getCategoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
        }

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

        // 1. Revert previous balances
        revertBalanceChange(tx.getAccount(), tx.getToAccount(), tx.getType(), tx.getAmount());

        // 2. Fetch updated accounts
        Account sourceAccount = accountRepository.findByIdAndUserId(request.getAccountId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Source account not found"));

        Account destAccount = null;
        if (request.getType() == Transaction.TransactionType.TRANSFER) {
            if (request.getToAccountId() == null) {
                throw new BadRequestException("Destination account is required for transfers");
            }
            if (request.getAccountId().equals(request.getToAccountId())) {
                throw new BadRequestException("Cannot transfer to the same account");
            }
            destAccount = accountRepository.findByIdAndUserId(request.getToAccountId(), userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Destination account not found"));
        }

        Category category = null;
        if (request.getCategoryId() != null) {
            category = categoryRepository.findById(request.getCategoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
        }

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
        tx.setPaymentMethod(request.getPaymentMethod());
        tx.setReceiptUrl(request.getReceiptUrl());
        tx.setNotes(request.getNotes());

        Transaction updated = transactionRepository.save(tx);
        return mapToResponse(updated);
    }

    @Transactional
    public void deleteTransaction(Long userId, Long transactionId) {
        Transaction tx = transactionRepository.findByIdAndUserId(transactionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found"));

        // Revert balance change
        revertBalanceChange(tx.getAccount(), tx.getToAccount(), tx.getType(), tx.getAmount());

        transactionRepository.delete(tx);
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
        Sort sort = Sort.by(Sort.Direction.fromString(sortDir), sortBy);
        Pageable pageable = PageRequest.of(page, size, sort);

        Specification<Transaction> spec = (root, query, cb) -> {
            var predicates = cb.conjunction();
            predicates.getExpressions().add(cb.equal(root.get("user").get("id"), userId));

            if (type != null) {
                predicates.getExpressions().add(cb.equal(root.get("type"), type));
            }
            if (categoryId != null) {
                predicates.getExpressions().add(cb.equal(root.get("category").get("id"), categoryId));
            }
            if (accountId != null) {
                predicates.getExpressions().add(cb.or(
                        cb.equal(root.get("account").get("id"), accountId),
                        cb.equal(root.get("toAccount").get("id"), accountId)
                ));
            }
            if (startDate != null) {
                predicates.getExpressions().add(cb.greaterThanOrEqualTo(root.get("transactionDate"), startDate));
            }
            if (endDate != null) {
                predicates.getExpressions().add(cb.lessThanOrEqualTo(root.get("transactionDate"), endDate));
            }
            if (search != null && !search.trim().isEmpty()) {
                String searchPattern = "%" + search.trim().toLowerCase() + "%";
                predicates.getExpressions().add(cb.or(
                        cb.like(cb.lower(root.get("title")), searchPattern),
                        cb.like(cb.lower(root.get("description")), searchPattern),
                        cb.like(cb.lower(root.get("notes")), searchPattern)
                ));
            }
            return predicates;
        };

        return transactionRepository.findAll(spec, pageable).map(this::mapToResponse);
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
