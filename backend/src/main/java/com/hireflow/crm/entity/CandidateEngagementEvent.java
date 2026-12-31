package com.hireflow.crm.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "candidate_engagement_events")
public class CandidateEngagementEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "candidate_profile_id", nullable = false)
    private Long candidateProfileId;

    @Column(nullable = false, length = 40)
    private String channel;

    @Column(nullable = false, length = 20)
    private String direction = "OUTBOUND";

    @Column(nullable = false, length = 255)
    private String subject;

    @Column(name = "message_excerpt", columnDefinition = "TEXT")
    private String messageExcerpt;

    @Column(name = "delivery_status", nullable = false, length = 40)
    private String deliveryStatus;

    @Column(name = "provider_error", columnDefinition = "TEXT")
    private String providerError;

    @Column(name = "delivery_id")
    private Long deliveryId;

    @Column(name = "actor_email", nullable = false, length = 255)
    private String actorEmail;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt = Instant.now();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public Long getCandidateProfileId() { return candidateProfileId; }
    public void setCandidateProfileId(Long candidateProfileId) { this.candidateProfileId = candidateProfileId; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }
    public String getMessageExcerpt() { return messageExcerpt; }
    public void setMessageExcerpt(String messageExcerpt) { this.messageExcerpt = messageExcerpt; }
    public String getDeliveryStatus() { return deliveryStatus; }
    public void setDeliveryStatus(String deliveryStatus) { this.deliveryStatus = deliveryStatus; }
    public String getProviderError() { return providerError; }
    public void setProviderError(String providerError) { this.providerError = providerError; }
    public Long getDeliveryId() { return deliveryId; }
    public void setDeliveryId(Long deliveryId) { this.deliveryId = deliveryId; }
    public String getActorEmail() { return actorEmail; }
    public void setActorEmail(String actorEmail) { this.actorEmail = actorEmail; }
    public Instant getOccurredAt() { return occurredAt; }
    public void setOccurredAt(Instant occurredAt) { this.occurredAt = occurredAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
