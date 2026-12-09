package com.fintrack.service;

import com.fintrack.dto.account.AccountRequest;
import com.fintrack.dto.account.AccountResponse;
import com.fintrack.entity.Account;
import com.fintrack.entity.User;
import com.fintrack.exception.ResourceNotFoundException;
import com.fintrack.repository.AccountRepository;
import com.fintrack.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AccountService {

    private final AccountRepository accountRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<AccountResponse> getUserAccounts(Long userId) {
        return accountRepository.findByUserIdAndActiveTrueOrderByNameAsc(userId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public AccountResponse createAccount(Long userId, AccountRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Account account = Account.builder()
                .user(user)
                .name(request.getName().trim())
                .type(request.getType())
                .balance(request.getBalance())
                .currency(request.getCurrency() != null ? request.getCurrency() : user.getCurrency())
                .accountNumber(request.getAccountNumber())
                .color(request.getColor() != null ? request.getColor() : "#4F46E5")
                .active(true)
                .build();

        return mapToResponse(accountRepository.save(account));
    }

    @Transactional
    public AccountResponse updateAccount(Long userId, Long accountId, AccountRequest request) {
        Account account = accountRepository.findByIdAndUserId(accountId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));

        account.setName(request.getName().trim());
        account.setType(request.getType());
        account.setColor(request.getColor());
        account.setAccountNumber(request.getAccountNumber());
        if (request.getCurrency() != null) {
            account.setCurrency(request.getCurrency());
        }

        return mapToResponse(accountRepository.save(account));
    }

    @Transactional
    public void deleteAccount(Long userId, Long accountId) {
        Account account = accountRepository.findByIdAndUserId(accountId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));

        // Soft delete to preserve historical transactions
        account.setActive(false);
        accountRepository.save(account);
    }

    private AccountResponse mapToResponse(Account account) {
        return AccountResponse.builder()
                .id(account.getId())
                .name(account.getName())
                .type(account.getType())
                .balance(account.getBalance())
                .currency(account.getCurrency())
                .accountNumber(account.getAccountNumber())
                .color(account.getColor())
                .active(account.isActive())
                .createdAt(account.getCreatedAt())
                .build();
    }
}
