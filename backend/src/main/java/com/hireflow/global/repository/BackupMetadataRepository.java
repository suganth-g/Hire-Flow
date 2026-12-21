package com.hireflow.global.repository;

import com.hireflow.global.entity.BackupMetadata;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface BackupMetadataRepository extends JpaRepository<BackupMetadata, Long> {
    Optional<BackupMetadata> findByBackupKey(String backupKey);
    List<BackupMetadata> findAllByOrderByCreatedAtDesc();
}
