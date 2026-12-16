package com.hireflow.platform.service;

import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.enterprise.service.TenantAccessService;
import com.hireflow.platform.entity.IncidentEvent;
import com.hireflow.platform.entity.PlatformIncident;
import com.hireflow.platform.repository.IncidentEventRepository;
import com.hireflow.platform.repository.PlatformIncidentRepository;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class IncidentService {

    private static final Set<String> VALID_SEVERITY = Set.of("CRITICAL", "HIGH", "MEDIUM", "LOW");
    private static final Set<String> VALID_STATUS = Set.of("INVESTIGATING", "IDENTIFIED", "MONITORING", "RESOLVED", "CLOSED");

    public record CreateIncidentRequest(
            @NotBlank String title,
            @NotBlank String description,
            String severity,
            String ownerEmail,
            String customerImpact
    ) {}

    public record UpdateIncidentRequest(
            String status,
            String severity,
            String ownerEmail,
            String customerImpact,
            String recoveryActions,
            String postIncidentReport
    ) {}

    public record AddIncidentEventRequest(
            String eventType,
            @NotBlank String notes
    ) {}

    public record IncidentDto(
            Long id, String incidentKey, String title, String description,
            String severity, String status, String ownerEmail, String customerImpact,
            String recoveryActions, String postIncidentReport, Instant resolvedAt,
            String createdBy, Instant createdAt, Instant updatedAt
    ) {}

    public record IncidentEventDto(
            Long id, Long incidentId, String actorEmail, String eventType, String notes, Instant createdAt
    ) {}

    private final PlatformIncidentRepository incidentRepository;
    private final IncidentEventRepository eventRepository;
    private final TenantAccessService tenantAccess;

    public IncidentService(
            PlatformIncidentRepository incidentRepository,
            IncidentEventRepository eventRepository,
            TenantAccessService tenantAccess) {
        this.incidentRepository = incidentRepository;
        this.eventRepository = eventRepository;
        this.tenantAccess = tenantAccess;
    }

    @Transactional(readOnly = true)
    public List<IncidentDto> listIncidents() {
        return incidentRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public IncidentDto createIncident(String adminEmail, CreateIncidentRequest req) {
        String severity = req.severity() != null ? req.severity().trim().toUpperCase() : "MEDIUM";
        if (!VALID_SEVERITY.contains(severity)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid severity: " + severity);
        }

        PlatformIncident inc = new PlatformIncident();
        inc.setIncidentKey("INC-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        inc.setTitle(req.title().trim());
        inc.setDescription(req.description().trim());
        inc.setSeverity(severity);
        inc.setStatus("INVESTIGATING");
        inc.setOwnerEmail(req.ownerEmail() != null && !req.ownerEmail().isBlank() ? req.ownerEmail().trim().toLowerCase() : adminEmail);
        inc.setCustomerImpact(req.customerImpact());
        inc.setCreatedBy(adminEmail);
        inc = incidentRepository.save(inc);

        recordEvent(inc, adminEmail, "CREATED", "Incident opened with severity " + severity);
        tenantAccess.recordAudit(null, adminEmail, "CREATE_INCIDENT:" + severity, "PLATFORM_INCIDENT", inc.getIncidentKey());
        return toDto(inc);
    }

    @Transactional
    public IncidentDto updateIncident(String adminEmail, Long id, UpdateIncidentRequest req) {
        PlatformIncident inc = incidentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found"));

        if (req.severity() != null && !req.severity().isBlank()) {
            String sev = req.severity().trim().toUpperCase();
            if (!VALID_SEVERITY.contains(sev)) throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid severity");
            inc.setSeverity(sev);
        }
        if (req.status() != null && !req.status().isBlank()) {
            String st = req.status().trim().toUpperCase();
            if (!VALID_STATUS.contains(st)) throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status");
            inc.setStatus(st);
            if ("RESOLVED".equals(st) || "CLOSED".equals(st)) {
                inc.setResolvedAt(Instant.now());
            }
            recordEvent(inc, adminEmail, "STATUS_CHANGE", "Status changed to " + st);
        }
        if (req.ownerEmail() != null) inc.setOwnerEmail(req.ownerEmail().trim().toLowerCase());
        if (req.customerImpact() != null) inc.setCustomerImpact(req.customerImpact());
        if (req.recoveryActions() != null) inc.setRecoveryActions(req.recoveryActions());
        if (req.postIncidentReport() != null) inc.setPostIncidentReport(req.postIncidentReport());

        inc = incidentRepository.save(inc);
        tenantAccess.recordAudit(null, adminEmail, "UPDATE_INCIDENT:" + inc.getStatus(), "PLATFORM_INCIDENT", inc.getIncidentKey());
        return toDto(inc);
    }

    @Transactional(readOnly = true)
    public List<IncidentEventDto> getEvents(Long incidentId) {
        return eventRepository.findByIncidentIdOrderByCreatedAtAsc(incidentId).stream()
                .map(this::toEventDto)
                .toList();
    }

    @Transactional
    public IncidentEventDto addEvent(String adminEmail, Long incidentId, AddIncidentEventRequest req) {
        PlatformIncident inc = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found"));
        String type = req.eventType() != null && !req.eventType().isBlank() ? req.eventType().trim().toUpperCase() : "INVESTIGATION_NOTE";
        IncidentEvent ev = recordEvent(inc, adminEmail, type, req.notes().trim());
        return toEventDto(ev);
    }

    private IncidentEvent recordEvent(PlatformIncident inc, String actorEmail, String eventType, String notes) {
        IncidentEvent ev = new IncidentEvent();
        ev.setIncident(inc);
        ev.setActorEmail(actorEmail);
        ev.setEventType(eventType);
        ev.setNotes(notes);
        return eventRepository.save(ev);
    }

    private IncidentDto toDto(PlatformIncident i) {
        return new IncidentDto(
                i.getId(), i.getIncidentKey(), i.getTitle(), i.getDescription(),
                i.getSeverity(), i.getStatus(), i.getOwnerEmail(), i.getCustomerImpact(),
                i.getRecoveryActions(), i.getPostIncidentReport(), i.getResolvedAt(),
                i.getCreatedBy(), i.getCreatedAt(), i.getUpdatedAt()
        );
    }

    private IncidentEventDto toEventDto(IncidentEvent e) {
        return new IncidentEventDto(e.getId(), e.getIncident().getId(), e.getActorEmail(), e.getEventType(), e.getNotes(), e.getCreatedAt());
    }
}
