package com.hireflow.global.repository;

import com.hireflow.global.entity.RegionalRoutingPolicy;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface RegionalRoutingPolicyRepository extends JpaRepository<RegionalRoutingPolicy, Long> {
    Optional<RegionalRoutingPolicy> findByPolicyKey(String policyKey);
}
