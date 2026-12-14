package com.hireflow.coding.repository;

import com.hireflow.coding.entity.ContestRegistration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ContestRegistrationRepository extends JpaRepository<ContestRegistration, Long> {
    boolean existsByContestIdAndUserId(Long contestId, Long userId);
    Optional<ContestRegistration> findByContestIdAndUserId(Long contestId, Long userId);
    long countByContestId(Long contestId);
}
