package com.hireflow.platform.service;

import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.enterprise.service.TenantAccessService;
import com.hireflow.platform.entity.ReleaseRecord;
import com.hireflow.platform.repository.ReleaseRecordRepository;
import jakarta.validation.constraints.NotBlank;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class ReleaseService {

    public record CreateReleaseRequest(
            @NotBlank String version,
            @NotBlank String environment,
            String gitSha,
            String notes
    ) {}

    public record ReleaseDto(
            Long id, String version, String environment, String gitSha,
            String status, boolean smokeTestPassed, String notes,
            String deployedBy, Instant deployedAt
    ) {}

    private final ReleaseRecordRepository releaseRepository;
    private final PlatformMonitoringService monitoringService;
    private final TenantAccessService tenantAccess;

    public ReleaseService(
            ReleaseRecordRepository releaseRepository,
            PlatformMonitoringService monitoringService,
            TenantAccessService tenantAccess) {
        this.releaseRepository = releaseRepository;
        this.monitoringService = monitoringService;
        this.tenantAccess = tenantAccess;
    }

    @Transactional(readOnly = true)
    public List<ReleaseDto> listReleases() {
        return releaseRepository.findAllByOrderByDeployedAtDesc().stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public ReleaseDto recordRelease(String adminEmail, CreateReleaseRequest req) {
        var health = monitoringService.checkAllServices(false);
        boolean smokeOk = !"CRITICAL".equalsIgnoreCase(health.overallStatus());

        ReleaseRecord rec = new ReleaseRecord();
        rec.setVersion(req.version().trim());
        rec.setEnvironment(req.environment().trim().toLowerCase());
        rec.setGitSha(req.gitSha());
        rec.setStatus(smokeOk ? "DEPLOYED" : "DEGRADED_DEPLOY");
        rec.setSmokeTestPassed(smokeOk);
        rec.setNotes(req.notes());
        rec.setDeployedBy(adminEmail);
        rec.setDeployedAt(Instant.now());
        rec = releaseRepository.save(rec);

        tenantAccess.recordAudit(null, adminEmail, "RECORD_RELEASE:" + rec.getVersion(), "RELEASE", String.valueOf(rec.getId()));
        return toDto(rec);
    }

    @Transactional
    public ReleaseDto runSmokeTest(String adminEmail, Long id) {
        ReleaseRecord rec = releaseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Release record not found"));
        var health = monitoringService.checkAllServices(true);
        boolean ok = !"CRITICAL".equalsIgnoreCase(health.overallStatus());
        rec.setSmokeTestPassed(ok);
        if (!ok) {
            rec.setStatus("SMOKE_FAILED");
        } else if (!"ROLLED_BACK".equalsIgnoreCase(rec.getStatus())) {
            rec.setStatus("VERIFIED");
        }
        rec = releaseRepository.save(rec);
        tenantAccess.recordAudit(null, adminEmail, "RUN_SMOKE_TEST:" + ok, "RELEASE", String.valueOf(id));
        return toDto(rec);
    }

    @Transactional
    public ReleaseDto markRollback(String adminEmail, Long id, String reason) {
        ReleaseRecord rec = releaseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Release record not found"));
        rec.setStatus("ROLLED_BACK");
        rec.setNotes((rec.getNotes() != null ? rec.getNotes() + " | " : "") + "Rollback: " + (reason != null ? reason : "Operator initiated rollback"));
        rec = releaseRepository.save(rec);
        tenantAccess.recordAudit(null, adminEmail, "ROLLBACK_RELEASE:" + rec.getVersion(), "RELEASE", String.valueOf(id));
        return toDto(rec);
    }

    private ReleaseDto toDto(ReleaseRecord r) {
        return new ReleaseDto(
                r.getId(), r.getVersion(), r.getEnvironment(), r.getGitSha(),
                r.getStatus(), r.isSmokeTestPassed(), r.getNotes(),
                r.getDeployedBy(), r.getDeployedAt()
        );
    }
}
