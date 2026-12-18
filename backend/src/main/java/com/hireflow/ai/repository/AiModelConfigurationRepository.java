package com.hireflow.ai.repository;

import com.hireflow.ai.entity.AiModelConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AiModelConfigurationRepository extends JpaRepository<AiModelConfiguration, Long> {
    Optional<AiModelConfiguration> findByModelKey(String modelKey);
    List<AiModelConfiguration> findAllByOrderByIsDefaultDescIdAsc();
}
