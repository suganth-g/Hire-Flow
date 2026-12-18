package com.hireflow.ai.repository;

import com.hireflow.ai.entity.AiPromptTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AiPromptTemplateRepository extends JpaRepository<AiPromptTemplate, Long> {
    Optional<AiPromptTemplate> findByTemplateKey(String templateKey);
    List<AiPromptTemplate> findAllByOrderByCategoryAscIdAsc();
}
