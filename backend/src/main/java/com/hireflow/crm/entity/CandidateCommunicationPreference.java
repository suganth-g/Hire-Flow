package com.hireflow.crm.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "candidate_communication_preferences")
public class CandidateCommunicationPreference extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "candidate_profile_id", nullable = false, unique = true)
    private Long candidateProfileId;

    @Column(name = "email_opt_in", nullable = false)
    private boolean emailOptIn = true;

    @Column(name = "in_app_opt_in", nullable = false)
    private boolean inAppOptIn = true;

    @Column(name = "campaign_opt_in", nullable = false)
    private boolean campaignOptIn = true;

    @Column(name = "preferred_channel", nullable = false, length = 30)
    private String preferredChannel = "EMAIL";

    @Column(name = "do_not_contact", nullable = false)
    private boolean doNotContact = false;

    @Column(name = "updated_by_email", length = 255)
    private String updatedByEmail;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public Long getCandidateProfileId() { return candidateProfileId; }
    public void setCandidateProfileId(Long candidateProfileId) { this.candidateProfileId = candidateProfileId; }
    public boolean isEmailOptIn() { return emailOptIn; }
    public void setEmailOptIn(boolean emailOptIn) { this.emailOptIn = emailOptIn; }
    public boolean isInAppOptIn() { return inAppOptIn; }
    public void setInAppOptIn(boolean inAppOptIn) { this.inAppOptIn = inAppOptIn; }
    public boolean isCampaignOptIn() { return campaignOptIn; }
    public void setCampaignOptIn(boolean campaignOptIn) { this.campaignOptIn = campaignOptIn; }
    public String getPreferredChannel() { return preferredChannel; }
    public void setPreferredChannel(String preferredChannel) { this.preferredChannel = preferredChannel; }
    public boolean isDoNotContact() { return doNotContact; }
    public void setDoNotContact(boolean doNotContact) { this.doNotContact = doNotContact; }
    public String getUpdatedByEmail() { return updatedByEmail; }
    public void setUpdatedByEmail(String updatedByEmail) { this.updatedByEmail = updatedByEmail; }
}
