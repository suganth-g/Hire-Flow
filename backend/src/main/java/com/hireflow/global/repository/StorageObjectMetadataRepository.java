package com.hireflow.global.repository;

import com.hireflow.global.entity.StorageObjectMetadata;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface StorageObjectMetadataRepository extends JpaRepository<StorageObjectMetadata, Long> {
    Optional<StorageObjectMetadata> findByObjectKey(String objectKey);
    List<StorageObjectMetadata> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    List<StorageObjectMetadata> findTop100ByOrderByCreatedAtDesc();
}
