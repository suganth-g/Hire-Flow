package com.hireflow.ecosystem.repository;

import com.hireflow.ecosystem.entity.DeveloperAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface DeveloperAccountRepository extends JpaRepository<DeveloperAccount, Long> {
    Optional<DeveloperAccount> findByUserId(Long userId);
}
