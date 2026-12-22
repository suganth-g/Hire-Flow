package com.hireflow.ecosystem.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "custom_domains")
public class CustomDomain extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "domain_name", nullable = false, unique = true, length = 255)
    private String domainName;

    @Column(name = "verification_token", nullable = false, length = 120)
    private String verificationToken;

    @Column(name = "verification_method", nullable = false, length = 20)
    private String verificationMethod = "TXT";

    @Column(name = "dns_verified", nullable = false)
    private boolean dnsVerified = false;

    @Column(name = "tls_status", nullable = false, length = 30)
    private String tlsStatus = "NOT_PROVISIONED";

    @Column(nullable = false, length = 30)
    private String status = "PENDING_DNS";

    @Column(name = "last_checked_at")
    private Instant lastCheckedAt;

    @Column(name = "last_check_details", length = 500)
    private String lastCheckDetails;

    @Column(name = "activated_at")
    private Instant activatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public String getDomainName() { return domainName; }
    public void setDomainName(String domainName) { this.domainName = domainName; }
    public String getVerificationToken() { return verificationToken; }
    public void setVerificationToken(String verificationToken) { this.verificationToken = verificationToken; }
    public String getVerificationMethod() { return verificationMethod; }
    public void setVerificationMethod(String verificationMethod) { this.verificationMethod = verificationMethod; }
    public boolean isDnsVerified() { return dnsVerified; }
    public void setDnsVerified(boolean dnsVerified) { this.dnsVerified = dnsVerified; }
    public String getTlsStatus() { return tlsStatus; }
    public void setTlsStatus(String tlsStatus) { this.tlsStatus = tlsStatus; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getLastCheckedAt() { return lastCheckedAt; }
    public void setLastCheckedAt(Instant lastCheckedAt) { this.lastCheckedAt = lastCheckedAt; }
    public String getLastCheckDetails() { return lastCheckDetails; }
    public void setLastCheckDetails(String lastCheckDetails) { this.lastCheckDetails = lastCheckDetails; }
    public Instant getActivatedAt() { return activatedAt; }
    public void setActivatedAt(Instant activatedAt) { this.activatedAt = activatedAt; }
}
