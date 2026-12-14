package com.financewise.repository;

import com.financewise.entity.BudgetPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BudgetPlanRepository extends JpaRepository<BudgetPlan, Long> {
    List<BudgetPlan> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<BudgetPlan> findByIdAndUserId(Long id, Long userId);
    Optional<BudgetPlan> findFirstByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    @Query("SELECT COUNT(b) FROM BudgetPlan b WHERE b.user.id = :userId")
    long countByUserId(@Param("userId") Long userId);

    @Query("SELECT COALESCE(AVG(b.savingsPercent), 0.0) FROM BudgetPlan b WHERE b.user.id = :userId")
    Double findAverageSavingsRateByUserId(@Param("userId") Long userId);
}
