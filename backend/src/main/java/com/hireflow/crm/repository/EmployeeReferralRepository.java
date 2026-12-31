package com.hireflow.crm.repository;

import com.hireflow.crm.entity.EmployeeReferral;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface EmployeeReferralRepository extends JpaRepository<EmployeeReferral, Long> {
    List<EmployeeReferral> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    List<EmployeeReferral> findByOrganizationIdAndReferrerEmailOrderByCreatedAtDesc(Long organizationId, String referrerEmail);
    Optional<EmployeeReferral> findByIdAndOrganizationId(Long id, Long organizationId);
}
