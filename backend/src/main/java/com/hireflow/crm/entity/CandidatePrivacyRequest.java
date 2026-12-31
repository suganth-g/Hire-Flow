package com.hireflow.crm.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "candidate_privacy_requests")
public class CandidatePrivacyRequest extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "candidate_profile_id", nullable = false)
    private Long candidateProfileId;

    @Column(name = "request_type", nullable = false, length = 40)
    private String requestType;

    @Column(nullable = false, length = 30)
    private String status = "OPEN";

    @Column(name = "requested_by_email", nullable = false, length = 255)
    private String requestedByEmail;

    @Column(name = "export_payload_json", columnDefinition = "TEXT")
    private String exportPayloadJson;

    @Column(name = "resolution_notes", columnDefinition = "TEXT")
    private String resolutionNotes;

    @Column(name = "processed_by_email", length = 255)
    private String processedByEmail;

    @Column(name = "completed_at")
    private Instant completedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public Long getCandidateProfileId() { return candidateProfileId; }
    public void setCandidateProfileId(Long candidateProfileId) { this.candidateProfileId = candidateProfileId; }
    public String getRequestType() { return requestType; }
    public void setRequestType(String requestType) { this.requestType = requestType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRequestedByEmail() { return requestedByEmail; }
    public void setRequestedByEmail(String requestedByEmail) { this.requestedByEmail = requestedByEmail; }
    public String getExportPayloadJson() { return exportPayloadJson; }
    public void setExportPayloadJson(String exportPayloadJson) { this.exportPayloadJson = exportPayloadJson; }
    public String getResolutionNotes() { return resolutionNotes; }
    public void setResolutionNotes(String resolutionNotes) { this.resolutionNotes = resolutionNotes; }
    public String getProcessedByEmail() { return processedByEmail; }
    public void setProcessedByEmail(String processedByEmail) { this.processedByEmail = processedByEmail; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
}
