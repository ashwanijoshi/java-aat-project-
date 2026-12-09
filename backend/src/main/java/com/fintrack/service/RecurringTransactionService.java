package com.fintrack.service;

import com.fintrack.dto.recurring.RecurringTransactionRequest;
import com.fintrack.dto.recurring.RecurringTransactionResponse;
import com.fintrack.dto.transaction.TransactionRequest;
import com.fintrack.entity.Account;
import com.fintrack.entity.Category;
import com.fintrack.entity.Notification;
import com.fintrack.entity.RecurringTransaction;
import com.fintrack.entity.Transaction;
import com.fintrack.entity.User;
import com.fintrack.exception.BadRequestException;
import com.fintrack.exception.ResourceNotFoundException;
import com.fintrack.repository.AccountRepository;
import com.fintrack.repository.CategoryRepository;
import com.fintrack.repository.RecurringTransactionRepository;
import com.fintrack.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecurringTransactionService {

    private final RecurringTransactionRepository recurringRepository;
    private final AccountRepository accountRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    @Lazy
    private final TransactionService transactionService;
    @Lazy
    private final NotificationService notificationService;

    @Transactional(readOnly = true)
    public List<RecurringTransactionResponse> getUserRecurring(Long userId) {
        return recurringRepository.findByUserIdOrderByNextExecutionDateAsc(userId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public RecurringTransactionResponse createRecurring(Long userId, RecurringTransactionRequest request) {
        if (request.getType() == Transaction.TransactionType.TRANSFER) {
            throw new BadRequestException("Recurring transfers are not supported; please select Income or Expense");
        }
        if (request.getEndDate() != null && request.getEndDate().isBefore(request.getStartDate())) {
            throw new BadRequestException("End date cannot be before start date");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Account account = accountRepository.findByIdAndUserId(request.getAccountId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
        if (!account.isActive()) {
            throw new BadRequestException("Account '" + account.getName() + "' is inactive");
        }

        Category category = null;
        if (request.getCategoryId() != null) {
            category = categoryRepository.findById(request.getCategoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
            if (category.getUser() != null && !category.getUser().getId().equals(userId)) {
                throw new ResourceNotFoundException("Category not found");
            }
            if (request.getType() == Transaction.TransactionType.EXPENSE && category.getType() != Category.CategoryType.EXPENSE) {
                throw new BadRequestException("Selected category '" + category.getName() + "' is not an expense category");
            }
            if (request.getType() == Transaction.TransactionType.INCOME && category.getType() != Category.CategoryType.INCOME) {
                throw new BadRequestException("Selected category '" + category.getName() + "' is not an income category");
            }
        }

        RecurringTransaction rec = RecurringTransaction.builder()
                .user(user)
                .account(account)
                .category(category)
                .type(request.getType())
                .amount(request.getAmount())
                .title(request.getTitle().trim())
                .frequency(request.getFrequency())
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .nextExecutionDate(request.getStartDate())
                .active(true)
                .build();

        return mapToResponse(recurringRepository.save(rec));
    }

    @Transactional
    public RecurringTransactionResponse toggleStatus(Long userId, Long recurringId) {
        RecurringTransaction rec = recurringRepository.findByIdAndUserId(recurringId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Recurring transaction not found"));

        rec.setActive(!rec.isActive());
        return mapToResponse(recurringRepository.save(rec));
    }

    @Transactional
    public void deleteRecurring(Long userId, Long recurringId) {
        RecurringTransaction rec = recurringRepository.findByIdAndUserId(recurringId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Recurring transaction not found"));
        recurringRepository.delete(rec);
    }

    @Transactional
    public void processDueTransactions() {
        LocalDate today = LocalDate.now();
        List<RecurringTransaction> dueList = recurringRepository.findDueRecurringTransactions(today);

        log.info("Processing {} due recurring transactions for date {}", dueList.size(), today);

        for (RecurringTransaction rec : dueList) {
            try {
                // Avoid executing past the end date
                if (rec.getEndDate() != null && today.isAfter(rec.getEndDate())) {
                    rec.setActive(false);
                    recurringRepository.save(rec);
                    continue;
                }

                TransactionRequest txRequest = new TransactionRequest();
                txRequest.setAccountId(rec.getAccount().getId());
                txRequest.setCategoryId(rec.getCategory() != null ? rec.getCategory().getId() : null);
                txRequest.setType(rec.getType());
                txRequest.setAmount(rec.getAmount());
                txRequest.setTransactionDate(today);
                txRequest.setTitle("[Auto] " + rec.getTitle());
                txRequest.setDescription("Automated execution of recurring transaction #" + rec.getId());

                transactionService.createTransaction(rec.getUser().getId(), txRequest);

                rec.setLastExecutionDate(today);
                LocalDate nextDate = calculateNextDate(rec.getNextExecutionDate(), rec.getFrequency());
                while (!nextDate.isAfter(today)) {
                    nextDate = calculateNextDate(nextDate, rec.getFrequency());
                }
                rec.setNextExecutionDate(nextDate);
                recurringRepository.save(rec);

                notificationService.createNotification(
                        rec.getUser(),
                        "Recurring Payment Processed",
                        "Automated " + rec.getType() + " of ₹" + rec.getAmount() + " for '" + rec.getTitle() + "' was successfully recorded.",
                        Notification.NotificationType.RECURRING_PAYMENT,
                        "/transactions"
                );
            } catch (Exception e) {
                log.error("Failed executing recurring transaction id {}: {}", rec.getId(), e.getMessage());
            }
        }
    }

    private LocalDate calculateNextDate(LocalDate current, RecurringTransaction.RecurrenceFrequency freq) {
        return switch (freq) {
            case DAILY -> current.plusDays(1);
            case WEEKLY -> current.plusWeeks(1);
            case MONTHLY -> current.plusMonths(1);
            case YEARLY -> current.plusYears(1);
        };
    }

    private RecurringTransactionResponse mapToResponse(RecurringTransaction rec) {
        return RecurringTransactionResponse.builder()
                .id(rec.getId())
                .accountId(rec.getAccount().getId())
                .accountName(rec.getAccount().getName())
                .categoryId(rec.getCategory() != null ? rec.getCategory().getId() : null)
                .categoryName(rec.getCategory() != null ? rec.getCategory().getName() : "Uncategorized")
                .type(rec.getType())
                .amount(rec.getAmount())
                .title(rec.getTitle())
                .frequency(rec.getFrequency())
                .startDate(rec.getStartDate())
                .endDate(rec.getEndDate())
                .nextExecutionDate(rec.getNextExecutionDate())
                .lastExecutionDate(rec.getLastExecutionDate())
                .active(rec.isActive())
                .build();
    }
}
