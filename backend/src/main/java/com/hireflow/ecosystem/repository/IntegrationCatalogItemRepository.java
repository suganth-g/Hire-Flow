package com.hireflow.ecosystem.repository;

import com.hireflow.ecosystem.entity.IntegrationCatalogItem;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface IntegrationCatalogItemRepository extends JpaRepository<IntegrationCatalogItem, Long> {
    Optional<IntegrationCatalogItem> findByIntegrationKey(String integrationKey);
    List<IntegrationCatalogItem> findByPublishedTrueOrderByCategoryAscNameAsc();
    List<IntegrationCatalogItem> findAllByOrderByCategoryAscNameAsc();
}
