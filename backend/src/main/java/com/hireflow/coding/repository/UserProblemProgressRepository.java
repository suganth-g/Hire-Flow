package com.hireflow.coding.repository;

import com.hireflow.coding.entity.UserProblemProgress;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserProblemProgressRepository extends JpaRepository<UserProblemProgress, Long> {
    Optional<UserProblemProgress> findByUserIdAndProblemId(Long userId, Long problemId);
    List<UserProblemProgress> findByUserId(Long userId);
}
