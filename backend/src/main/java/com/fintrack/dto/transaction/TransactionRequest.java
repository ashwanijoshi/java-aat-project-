package com.fintrack.dto.transaction;

import com.fintrack.entity.Transaction;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class TransactionRequest {
    @NotNull(message = "Account is required")
    private Long accountId;

    private Long toAccountId; // Required for TRANSFER

    private Long categoryId; // Optional for TRANSFER

    @NotNull(message = "Transaction type is required")
    private Transaction.TransactionType type;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
    private BigDecimal amount;

    @NotNull(message = "Transaction date is required")
    private LocalDate transactionDate;

    @NotBlank(message = "Title is required")
    private String title;

    private String description;
    private Transaction.PaymentMethod paymentMethod = Transaction.PaymentMethod.ONLINE;
    private String receiptUrl;
    private String notes;
}
