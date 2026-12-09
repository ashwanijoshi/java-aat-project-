package com.fintrack.dto.transaction;

import com.fintrack.entity.Transaction;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionResponse {
    private Long id;
    private Long accountId;
    private String accountName;
    private Long toAccountId;
    private String toAccountName;
    private Long categoryId;
    private String categoryName;
    private String categoryIcon;
    private String categoryColor;
    private Transaction.TransactionType type;
    private BigDecimal amount;
    private LocalDate transactionDate;
    private String title;
    private String description;
    private Transaction.PaymentMethod paymentMethod;
    private String receiptUrl;
    private String notes;
    private LocalDateTime createdAt;
}
