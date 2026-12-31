package com.hireflow.crm.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "candidate_notes")
public class CandidateNote extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(name = "candidate_profile_id", nullable = false)
    private Long candidateProfileId;

    @Column(name = "author_email", nullable = false, length = 255)
    private String authorEmail;

    @Column(name = "note_body", nullable = false, columnDefinition = "TEXT")
    private String noteBody;

    @Column(nullable = false, length = 30)
    private String visibility = "TEAM";

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public Long getCandidateProfileId() { return candidateProfileId; }
    public void setCandidateProfileId(Long candidateProfileId) { this.candidateProfileId = candidateProfileId; }
    public String getAuthorEmail() { return authorEmail; }
    public void setAuthorEmail(String authorEmail) { this.authorEmail = authorEmail; }
    public String getNoteBody() { return noteBody; }
    public void setNoteBody(String noteBody) { this.noteBody = noteBody; }
    public String getVisibility() { return visibility; }
    public void setVisibility(String visibility) { this.visibility = visibility; }
}
