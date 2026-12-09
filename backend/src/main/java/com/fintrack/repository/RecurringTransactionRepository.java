package com.fintrack.repository;

import com.fintrack.entity.RecurringTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface RecurringTransactionRepository extends JpaRepository<RecurringTransaction, Long> {
    List<RecurringTransaction> findByUserIdOrderByNextExecutionDateAsc(Long userId);
    Optional<RecurringTransaction> findByIdAndUserId(Long id, Long userId);

    @Query("SELECT r FROM RecurringTransaction r WHERE r.active = true AND r.nextExecutionDate <= :currentDate")
    List<RecurringTransaction> findDueRecurringTransactions(@Param("currentDate") LocalDate currentDate);

    @Query("SELECT r FROM RecurringTransaction r WHERE r.user.id = :userId AND r.active = true AND r.nextExecutionDate BETWEEN :startDate AND :endDate ORDER BY r.nextExecutionDate ASC")
    List<RecurringTransaction> findUpcomingForUser(@Param("userId") Long userId,
                                                   @Param("startDate") LocalDate startDate,
                                                   @Param("endDate") LocalDate endDate);
}
