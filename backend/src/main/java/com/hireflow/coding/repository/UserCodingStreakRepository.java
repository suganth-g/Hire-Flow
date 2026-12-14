package com.hireflow.coding.repository;

import com.hireflow.coding.entity.UserCodingStreak;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserCodingStreakRepository extends JpaRepository<UserCodingStreak, Long> {
    Optional<UserCodingStreak> findByUserId(Long userId);
}
