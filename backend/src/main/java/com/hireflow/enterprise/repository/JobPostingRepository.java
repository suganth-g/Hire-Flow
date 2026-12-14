package com.hireflow.enterprise.repository;

import com.hireflow.enterprise.entity.JobPosting;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JobPostingRepository extends JpaRepository<JobPosting, Long> {
    List<JobPosting> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
}
