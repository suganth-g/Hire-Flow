package com.hireflow.ecosystem.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "white_label_configurations")
public class WhiteLabelConfiguration extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(nullable = false)
    private int version = 1;

    @Column(nullable = false, length = 30)
    private String status = "DRAFT";

    @Column(name = "brand_name", nullable = false, length = 120)
    private String brandName = "HireFlow";

    @Column(name = "logo_url", length = 500)
    private String logoUrl;

    @Column(name = "favicon_url", length = 500)
    private String faviconUrl;

    @Column(name = "primary_color", nullable = false, length = 20)
    private String primaryColor = "#2563EB";

    @Column(name = "secondary_color", nullable = false, length = 20)
    private String secondaryColor = "#F8FAFC";

    @Column(name = "surface_color", nullable = false, length = 20)
    private String surfaceColor = "#FFFFFF";

    @Column(name = "text_color", nullable = false, length = 20)
    private String textColor = "#0F172A";

    @Column(name = "login_headline", length = 200)
    private String loginHeadline;

    @Column(name = "login_subheadline", length = 300)
    private String loginSubheadline;

    @Column(name = "candidate_portal_title", length = 150)
    private String candidatePortalTitle;

    @Column(name = "email_header_text", length = 200)
    private String emailHeaderText;

    @Column(name = "report_footer_text", length = 300)
    private String reportFooterText;

    @Column(name = "footer_text", length = 300)
    private String footerText;

    @Column(name = "created_by_email", nullable = false, length = 255)
    private String createdByEmail;

    @Column(name = "published_at")
    private Instant publishedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrganizationId() { return organizationId; }
    public void setOrganizationId(Long organizationId) { this.organizationId = organizationId; }
    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }
    public String getLogoUrl() { return logoUrl; }
    public void setLogoUrl(String logoUrl) { this.logoUrl = logoUrl; }
    public String getFaviconUrl() { return faviconUrl; }
    public void setFaviconUrl(String faviconUrl) { this.faviconUrl = faviconUrl; }
    public String getPrimaryColor() { return primaryColor; }
    public void setPrimaryColor(String primaryColor) { this.primaryColor = primaryColor; }
    public String getSecondaryColor() { return secondaryColor; }
    public void setSecondaryColor(String secondaryColor) { this.secondaryColor = secondaryColor; }
    public String getSurfaceColor() { return surfaceColor; }
    public void setSurfaceColor(String surfaceColor) { this.surfaceColor = surfaceColor; }
    public String getTextColor() { return textColor; }
    public void setTextColor(String textColor) { this.textColor = textColor; }
    public String getLoginHeadline() { return loginHeadline; }
    public void setLoginHeadline(String loginHeadline) { this.loginHeadline = loginHeadline; }
    public String getLoginSubheadline() { return loginSubheadline; }
    public void setLoginSubheadline(String loginSubheadline) { this.loginSubheadline = loginSubheadline; }
    public String getCandidatePortalTitle() { return candidatePortalTitle; }
    public void setCandidatePortalTitle(String candidatePortalTitle) { this.candidatePortalTitle = candidatePortalTitle; }
    public String getEmailHeaderText() { return emailHeaderText; }
    public void setEmailHeaderText(String emailHeaderText) { this.emailHeaderText = emailHeaderText; }
    public String getReportFooterText() { return reportFooterText; }
    public void setReportFooterText(String reportFooterText) { this.reportFooterText = reportFooterText; }
    public String getFooterText() { return footerText; }
    public void setFooterText(String footerText) { this.footerText = footerText; }
    public String getCreatedByEmail() { return createdByEmail; }
    public void setCreatedByEmail(String createdByEmail) { this.createdByEmail = createdByEmail; }
    public Instant getPublishedAt() { return publishedAt; }
    public void setPublishedAt(Instant publishedAt) { this.publishedAt = publishedAt; }
}
