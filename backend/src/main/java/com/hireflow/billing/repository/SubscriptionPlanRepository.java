package com.hireflow.billing.repository;

import com.hireflow.billing.entity.SubscriptionPlan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SubscriptionPlanRepository extends JpaRepository<SubscriptionPlan, Long> {
    List<SubscriptionPlan> findByActiveTrueOrderByMonthlyPriceCentsAsc();
    Optional<SubscriptionPlan> findByCodeIgnoreCase(String code);
}
