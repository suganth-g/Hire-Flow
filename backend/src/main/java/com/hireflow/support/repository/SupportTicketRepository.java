package com.hireflow.support.repository;

import com.hireflow.support.entity.SupportTicket;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupportTicketRepository extends JpaRepository<SupportTicket, Long> {
    List<SupportTicket> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    List<SupportTicket> findByCreatedByIdOrderByCreatedAtDesc(Long userId);
    List<SupportTicket> findAllByOrderByCreatedAtDesc();
}
