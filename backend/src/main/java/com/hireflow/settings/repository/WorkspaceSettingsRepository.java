package com.hireflow.settings.repository;

import com.hireflow.settings.entity.WorkspaceSettings;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface WorkspaceSettingsRepository extends JpaRepository<WorkspaceSettings, Long> {
    Optional<WorkspaceSettings> findByUserId(Long userId);
}
