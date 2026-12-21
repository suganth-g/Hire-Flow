package com.hireflow.global.entity;

import com.hireflow.common.entity.BaseEntity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "backup_metadata")
public class BackupMetadata extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "backup_key", nullable = false, unique = true, length = 120)
    private String backupKey;

    @Column(name = "region_code", nullable = false, length = 40)
    private String regionCode = "us-east-1";

    @Column(name = "backup_type", nullable = false, length = 40)
    private String backupType = "LOGICAL_PG_DUMP";

    @Column(name = "storage_location", nullable = false, length = 500)
    private String storageLocation;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes = 0L;

    @Column(name = "sha256_checksum", length = 80)
    private String sha256Checksum;

    @Column(nullable = false)
    private boolean encrypted = true;

    @Column(name = "offsite_replicated", nullable = false)
    private boolean offsiteReplicated = false;

    @Column(name = "retention_days", nullable = false)
    private int retentionDays = 30;

    @Column(nullable = false, length = 30)
    private String status = "RECORDED";

    @Column(name = "verified_restore", nullable = false)
    private boolean verifiedRestore = false;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "created_by", nullable = false, length = 255)
    private String createdBy;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getBackupKey() { return backupKey; }
    public void setBackupKey(String backupKey) { this.backupKey = backupKey; }
    public String getRegionCode() { return regionCode; }
    public void setRegionCode(String regionCode) { this.regionCode = regionCode; }
    public String getBackupType() { return backupType; }
    public void setBackupType(String backupType) { this.backupType = backupType; }
    public String getStorageLocation() { return storageLocation; }
    public void setStorageLocation(String storageLocation) { this.storageLocation = storageLocation; }
    public long getSizeBytes() { return sizeBytes; }
    public void setSizeBytes(long sizeBytes) { this.sizeBytes = sizeBytes; }
    public String getSha256Checksum() { return sha256Checksum; }
    public void setSha256Checksum(String sha256Checksum) { this.sha256Checksum = sha256Checksum; }
    public boolean isEncrypted() { return encrypted; }
    public void setEncrypted(boolean encrypted) { this.encrypted = encrypted; }
    public boolean isOffsiteReplicated() { return offsiteReplicated; }
    public void setOffsiteReplicated(boolean offsiteReplicated) { this.offsiteReplicated = offsiteReplicated; }
    public int getRetentionDays() { return retentionDays; }
    public void setRetentionDays(int retentionDays) { this.retentionDays = retentionDays; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public boolean isVerifiedRestore() { return verifiedRestore; }
    public void setVerifiedRestore(boolean verifiedRestore) { this.verifiedRestore = verifiedRestore; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(Instant verifiedAt) { this.verifiedAt = verifiedAt; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
}
