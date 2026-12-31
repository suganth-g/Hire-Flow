package com.hireflow.crm.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "talent_pool_memberships")
public class TalentPoolMembership extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "pool_id", nullable = false)
    private Long poolId;

    @Column(name = "candidate_profile_id", nullable = false)
    private Long candidateProfileId;

    @Column(name = "availability_note", length = 255)
    private String availabilityNote;

    @Column(name = "interest_status", nullable = false, length = 40)
    private String interestStatus = "WARM";

    @Column(name = "last_engaged_at")
    private Instant lastEngagedAt;

    @Column(name = "added_by_email", nullable = false, length = 255)
    private String addedByEmail;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public Long getPoolId() { return poolId; }
    public void setPoolId(Long poolId) { this.poolId = poolId; }
    public Long getCandidateProfileId() { return candidateProfileId; }
    public void setCandidateProfileId(Long candidateProfileId) { this.candidateProfileId = candidateProfileId; }
    public String getAvailabilityNote() { return availabilityNote; }
    public void setAvailabilityNote(String availabilityNote) { this.availabilityNote = availabilityNote; }
    public String getInterestStatus() { return interestStatus; }
    public void setInterestStatus(String interestStatus) { this.interestStatus = interestStatus; }
    public Instant getLastEngagedAt() { return lastEngagedAt; }
    public void setLastEngagedAt(Instant lastEngagedAt) { this.lastEngagedAt = lastEngagedAt; }
    public String getAddedByEmail() { return addedByEmail; }
    public void setAddedByEmail(String addedByEmail) { this.addedByEmail = addedByEmail; }
}
