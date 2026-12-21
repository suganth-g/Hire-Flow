package com.hireflow.global.repository;

import com.hireflow.global.entity.SloDefinition;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SloDefinitionRepository extends JpaRepository<SloDefinition, Long> {
    Optional<SloDefinition> findBySloKey(String sloKey);
    List<SloDefinition> findAllByOrderBySloKeyAsc();
}
