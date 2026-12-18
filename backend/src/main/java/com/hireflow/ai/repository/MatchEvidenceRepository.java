package com.hireflow.ai.repository;

import com.hireflow.ai.entity.MatchEvidence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MatchEvidenceRepository extends JpaRepository<MatchEvidence, Long> {
    List<MatchEvidence> findByMatchIdOrderByWeightDescIdAsc(Long matchId);
}
