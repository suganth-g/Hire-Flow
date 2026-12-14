package com.hireflow.coding.repository;

import com.hireflow.coding.entity.ContestRanking;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ContestRankingRepository extends JpaRepository<ContestRanking, Long> {
    List<ContestRanking> findByContestIdOrderByTotalPointsDescPenaltySecondsAsc(Long contestId);
    Optional<ContestRanking> findByContestIdAndUserId(Long contestId, Long userId);
}
