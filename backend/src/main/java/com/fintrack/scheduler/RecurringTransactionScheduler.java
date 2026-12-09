package com.fintrack.scheduler;

import com.fintrack.service.RecurringTransactionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class RecurringTransactionScheduler {

    private final RecurringTransactionService recurringTransactionService;

    // Run every day at 00:05 AM
    @Scheduled(cron = "0 5 0 * * *")
    public void runDailyRecurringScheduler() {
        log.info("Running scheduled job: Recurring Transactions Processing...");
        recurringTransactionService.processDueTransactions();
    }
}
