package com.hireflow.workflow.repository;

import com.hireflow.workflow.entity.CommunicationDelivery;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CommunicationDeliveryRepository extends JpaRepository<CommunicationDelivery, Long> {
    List<CommunicationDelivery> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    Optional<CommunicationDelivery> findByIdAndOrganizationId(Long id, Long organizationId);
}
