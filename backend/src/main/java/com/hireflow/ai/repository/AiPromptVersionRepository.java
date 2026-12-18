package com.hireflow.ai.repository;

import com.hireflow.ai.entity.AiPromptVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AiPromptVersionRepository extends JpaRepository<AiPromptVersion, Long> {
    List<AiPromptVersion> findByTemplateIdOrderByVersionDesc(Long templateId);
    Optional<AiPromptVersion> findByTemplateIdAndVersion(Long templateId, int version);
}
