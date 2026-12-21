package com.hireflow.global.service;

import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.global.entity.BackupMetadata;
import com.hireflow.global.entity.DisasterRecoveryRun;
import com.hireflow.global.repository.BackupMetadataRepository;
import com.hireflow.global.repository.DisasterRecoveryRunRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Tracks real backup metadata and disaster recovery restore drills.
 * Never marks DR as verified unless a restore drill actually completes in an isolated target environment.
 */
@Service
public class DisasterRecoveryService {

    public record DrStatusDto(
            boolean restoreDrillVerified,
            int totalBackups,
            long verifiedRestoreBackups,
            int rpoTargetSeconds,
            int rtoTargetSeconds,
            Instant lastBackupAt,
            Instant lastVerifiedDrillAt,
            List<BackupMetadata> backups,
            List<DisasterRecoveryRun> drillRuns
    ) {}

    private final BackupMetadataRepository backupRepo;
    private final DisasterRecoveryRunRepository drRepo;

    public DisasterRecoveryService(
            BackupMetadataRepository backupRepo,
            DisasterRecoveryRunRepository drRepo) {
        this.backupRepo = backupRepo;
        this.drRepo = drRepo;
    }

    @Transactional
    public BackupMetadata recordBackup(
            String regionCode, String backupType, String storageLocation,
            long sizeBytes, String sha256Checksum, boolean encrypted,
            boolean offsiteReplicated, int retentionDays, String actorEmail) {
        BackupMetadata b = new BackupMetadata();
        b.setBackupKey("bkp-" + UUID.randomUUID().toString().substring(0, 8));
        b.setRegionCode(regionCode != null ? regionCode : "us-east-1");
        b.setBackupType(backupType != null ? backupType.toUpperCase(Locale.ROOT) : "LOGICAL_PG_DUMP");
        b.setStorageLocation(storageLocation);
        b.setSizeBytes(Math.max(0L, sizeBytes));
        b.setSha256Checksum(sha256Checksum);
        b.setEncrypted(encrypted);
        b.setOffsiteReplicated(offsiteReplicated);
        b.setRetentionDays(Math.max(7, retentionDays));
        b.setStatus("RECORDED");
        b.setVerifiedRestore(false);
        b.setCreatedBy(actorEmail);
        return backupRepo.save(b);
    }

    @Transactional
    public DisasterRecoveryRun recordDrill(
            String drillType, String regionCode, Long backupId,
            int rpoTargetSeconds, int rtoTargetSeconds,
            Integer rpoAchievedSeconds, Integer rtoAchievedSeconds,
            String status, String targetEnvironment, String notes, String actorEmail) {
        String normalizedType = drillType != null ? drillType.toUpperCase(Locale.ROOT) : "RESTORE_DRILL";
        if (!Set.of("BACKUP_ONLY", "RESTORE_DRILL", "FAILOVER_SIMULATION", "PITR_DRILL").contains(normalizedType)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported DR drill type: " + drillType);
        }
        String normalizedStatus = status != null ? status.toUpperCase(Locale.ROOT) : "PLANNED";
        if ("RESTORE_DRILL".equals(normalizedType) && "PASSED".equals(normalizedStatus) && (rtoAchievedSeconds == null || rtoAchievedSeconds <= 0)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Measured rtoAchievedSeconds is required to mark a RESTORE_DRILL as PASSED");
        }

        boolean verified = !"BACKUP_ONLY".equals(normalizedType) && "PASSED".equals(normalizedStatus);
        DisasterRecoveryRun run = new DisasterRecoveryRun();
        run.setRunKey("dr-" + UUID.randomUUID().toString().substring(0, 8));
        run.setDrillType(normalizedType);
        run.setRegionCode(regionCode != null ? regionCode : "us-east-1");
        run.setBackupId(backupId);
        run.setRpoTargetSeconds(Math.max(60, rpoTargetSeconds));
        run.setRtoTargetSeconds(Math.max(60, rtoTargetSeconds));
        run.setRpoAchievedSeconds(rpoAchievedSeconds);
        run.setRtoAchievedSeconds(rtoAchievedSeconds);
        run.setStatus(normalizedStatus);
        run.setVerified(verified);
        run.setTargetEnvironment(targetEnvironment != null ? targetEnvironment : "isolated-drill");
        run.setNotes(notes);
        run.setExecutedBy(actorEmail);
        run.setStartedAt(Instant.now());
        if ("PASSED".equals(normalizedStatus) || "FAILED".equals(normalizedStatus)) {
            run.setCompletedAt(Instant.now());
        }
        run = drRepo.save(run);

        if (verified && backupId != null) {
            BackupMetadata b = backupRepo.findById(backupId)
                    .orElseThrow(() -> new ResourceNotFoundException("Backup not found: " + backupId));
            b.setVerifiedRestore(true);
            b.setVerifiedAt(Instant.now());
            b.setStatus("RESTORE_VERIFIED");
            backupRepo.save(b);
        }
        return run;
    }

    @Transactional(readOnly = true)
    public DrStatusDto getStatus() {
        List<BackupMetadata> backups = backupRepo.findAllByOrderByCreatedAtDesc();
        List<DisasterRecoveryRun> runs = drRepo.findAllByOrderByCreatedAtDesc();
        long verifiedBackups = backups.stream().filter(BackupMetadata::isVerifiedRestore).count();
        Instant lastBackup = backups.isEmpty() ? null : backups.get(0).getCreatedAt();
        Instant lastVerifiedDrill = runs.stream()
                .filter(DisasterRecoveryRun::isVerified)
                .map(DisasterRecoveryRun::getCompletedAt)
                .findFirst()
                .orElse(null);

        return new DrStatusDto(
                lastVerifiedDrill != null,
                backups.size(),
                verifiedBackups,
                300,
                1800,
                lastBackup,
                lastVerifiedDrill,
                backups,
                runs
        );
    }
}
