package com.financewise.repository;

import com.financewise.entity.SavingsGoal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface SavingsGoalRepository extends JpaRepository<SavingsGoal, Long> {
    List<SavingsGoal> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<SavingsGoal> findByIdAndUserId(Long id, Long userId);

    @Query("SELECT COUNT(s) FROM SavingsGoal s WHERE s.user.id = :userId")
    long countByUserId(@Param("userId") Long userId);

    @Query("SELECT COALESCE(SUM(s.goalAmount), 0) FROM SavingsGoal s WHERE s.user.id = :userId")
    BigDecimal sumGoalAmountByUserId(@Param("userId") Long userId);

    @Query("SELECT COALESCE(SUM(COALESCE(s.savedAmount, 0)), 0) FROM SavingsGoal s WHERE s.user.id = :userId")
    BigDecimal sumSavedAmountByUserId(@Param("userId") Long userId);
}
