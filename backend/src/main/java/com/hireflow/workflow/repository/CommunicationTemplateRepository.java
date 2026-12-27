package com.hireflow.workflow.repository;

import com.hireflow.workflow.entity.CommunicationTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CommunicationTemplateRepository extends JpaRepository<CommunicationTemplate, Long> {
    List<CommunicationTemplate> findByOrganizationIdOrderByTemplateKeyAscVersionDesc(Long organizationId);
    Optional<CommunicationTemplate> findByIdAndOrganizationId(Long id, Long organizationId);
    Optional<CommunicationTemplate> findFirstByOrganizationIdAndTemplateKeyAndStatusOrderByVersionDesc(Long organizationId, String templateKey, String status);
    Optional<CommunicationTemplate> findFirstByOrganizationIdAndTemplateKeyOrderByVersionDesc(Long organizationId, String templateKey);
}
