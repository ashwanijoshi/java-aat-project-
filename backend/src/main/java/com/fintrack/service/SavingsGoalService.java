package com.fintrack.service;

import com.fintrack.dto.goal.GoalContributionRequest;
import com.fintrack.dto.goal.SavingsGoalRequest;
import com.fintrack.dto.goal.SavingsGoalResponse;
import com.fintrack.entity.Account;
import com.fintrack.entity.GoalContribution;
import com.fintrack.entity.Notification;
import com.fintrack.entity.SavingsGoal;
import com.fintrack.entity.User;
import com.fintrack.exception.BadRequestException;
import com.fintrack.exception.ResourceNotFoundException;
import com.fintrack.repository.AccountRepository;
import com.fintrack.repository.GoalContributionRepository;
import com.fintrack.repository.SavingsGoalRepository;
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
public class SavingsGoalService {

    private final SavingsGoalRepository savingsGoalRepository;
    private final GoalContributionRepository goalContributionRepository;
    private final AccountRepository accountRepository;
    private final UserRepository userRepository;
    @Lazy
    private final NotificationService notificationService;

    @Transactional(readOnly = true)
    public List<SavingsGoalResponse> getUserGoals(Long userId) {
        return savingsGoalRepository.findByUserIdOrderByTargetDateAsc(userId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public SavingsGoalResponse createGoal(Long userId, SavingsGoalRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        SavingsGoal goal = SavingsGoal.builder()
                .user(user)
                .name(request.getName().trim())
                .targetAmount(request.getTargetAmount())
                .currentAmount(request.getCurrentAmount() != null ? request.getCurrentAmount() : BigDecimal.ZERO)
                .targetDate(request.getTargetDate())
                .description(request.getDescription())
                .color(request.getColor() != null ? request.getColor() : "#10B981")
                .status(SavingsGoal.GoalStatus.IN_PROGRESS)
                .build();

        return mapToResponse(savingsGoalRepository.save(goal));
    }

    @Transactional
    public SavingsGoalResponse updateGoal(Long userId, Long goalId, SavingsGoalRequest request) {
        SavingsGoal goal = savingsGoalRepository.findByIdAndUserId(goalId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Savings goal not found"));

        goal.setName(request.getName().trim());
        goal.setTargetAmount(request.getTargetAmount());
        if (request.getCurrentAmount() != null) {
            goal.setCurrentAmount(request.getCurrentAmount());
        }
        goal.setTargetDate(request.getTargetDate());
        goal.setDescription(request.getDescription());
        goal.setColor(request.getColor());

        if (goal.getCurrentAmount().compareTo(goal.getTargetAmount()) >= 0) {
            goal.setStatus(SavingsGoal.GoalStatus.COMPLETED);
        }

        return mapToResponse(savingsGoalRepository.save(goal));
    }

    @Transactional
    public SavingsGoalResponse addContribution(Long userId, Long goalId, GoalContributionRequest request) {
        SavingsGoal goal = savingsGoalRepository.findByIdAndUserId(goalId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Savings goal not found"));

        Account account = null;
        if (request.getAccountId() != null) {
            account = accountRepository.findByIdAndUserId(request.getAccountId(), userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Account not found"));

            if (account.getBalance().compareTo(request.getAmount()) < 0) {
                throw new BadRequestException("Insufficient balance in account " + account.getName());
            }
            account.setBalance(account.getBalance().subtract(request.getAmount()));
            accountRepository.save(account);
        }

        goal.setCurrentAmount(goal.getCurrentAmount().add(request.getAmount()));
        boolean isAchieved = goal.getCurrentAmount().compareTo(goal.getTargetAmount()) >= 0;
        if (isAchieved && goal.getStatus() != SavingsGoal.GoalStatus.COMPLETED) {
            goal.setStatus(SavingsGoal.GoalStatus.COMPLETED);
            notificationService.createNotification(
                    goal.getUser(),
                    "Goal Achieved! \uD83C\uDF89",
                    "Congratulations! You reached your savings target for " + goal.getName() + "!",
                    Notification.NotificationType.GOAL_REACHED,
                    "/savings-goals"
            );
        }

        SavingsGoal updatedGoal = savingsGoalRepository.save(goal);

        GoalContribution contribution = GoalContribution.builder()
                .goal(goal)
                .account(account)
                .amount(request.getAmount())
                .contributionDate(request.getContributionDate() != null ? request.getContributionDate() : LocalDate.now())
                .notes(request.getNotes())
                .build();

        goalContributionRepository.save(contribution);

        return mapToResponse(updatedGoal);
    }

    @Transactional
    public void deleteGoal(Long userId, Long goalId) {
        SavingsGoal goal = savingsGoalRepository.findByIdAndUserId(goalId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Savings goal not found"));
        savingsGoalRepository.delete(goal);
    }

    private SavingsGoalResponse mapToResponse(SavingsGoal goal) {
        BigDecimal remaining = goal.getTargetAmount().subtract(goal.getCurrentAmount());
        if (remaining.compareTo(BigDecimal.ZERO) < 0) remaining = BigDecimal.ZERO;

        double progress = goal.getTargetAmount().compareTo(BigDecimal.ZERO) > 0
                ? goal.getCurrentAmount().divide(goal.getTargetAmount(), 4, RoundingMode.HALF_UP).doubleValue() * 100.0
                : 0.0;

        return SavingsGoalResponse.builder()
                .id(goal.getId())
                .name(goal.getName())
                .targetAmount(goal.getTargetAmount())
                .currentAmount(goal.getCurrentAmount())
                .remainingAmount(remaining)
                .progressPercentage(Math.min(progress, 100.0))
                .targetDate(goal.getTargetDate())
                .description(goal.getDescription())
                .status(goal.getStatus())
                .color(goal.getColor())
                .build();
    }
}
