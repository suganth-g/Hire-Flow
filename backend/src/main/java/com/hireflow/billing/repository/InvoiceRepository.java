package com.hireflow.billing.repository;

import com.hireflow.billing.entity.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {
    List<Invoice> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    List<Invoice> findAllByOrderByCreatedAtDesc();
    Optional<Invoice> findByTransactionId(Long transactionId);
}
