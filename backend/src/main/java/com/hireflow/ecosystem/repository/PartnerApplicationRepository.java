package com.hireflow.ecosystem.repository;

import com.hireflow.ecosystem.entity.PartnerApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PartnerApplicationRepository extends JpaRepository<PartnerApplication, Long> {
    List<PartnerApplication> findByPartnerOrgIdOrderByCreatedAtDesc(Long partnerOrgId);
    List<PartnerApplication> findAllByOrderByCreatedAtDesc();
}
