package com.hireflow.billing.repository;

import com.hireflow.billing.entity.OrganizationSubscription;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrganizationSubscriptionRepository extends JpaRepository<OrganizationSubscription, Long> {
    Optional<OrganizationSubscription> findByOrganizationId(Long organizationId);
    List<OrganizationSubscription> findAllByOrderByUpdatedAtDesc();
    long countByStatus(String status);
}
