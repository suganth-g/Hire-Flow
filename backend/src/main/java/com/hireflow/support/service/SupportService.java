package com.hireflow.support.service;

import com.hireflow.auth.entity.User;
import com.hireflow.auth.repository.UserRepository;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.entity.OrganizationMembership;
import com.hireflow.enterprise.service.TenantAccessService;
import com.hireflow.notification.service.NotificationService;
import com.hireflow.support.entity.SupportMessage;
import com.hireflow.support.entity.SupportTicket;
import com.hireflow.support.repository.SupportMessageRepository;
import com.hireflow.support.repository.SupportTicketRepository;
import jakarta.validation.constraints.NotBlank;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class SupportService {

    private static final Set<String> VALID_STATUSES = Set.of(
            "OPEN", "IN_PROGRESS", "WAITING_FOR_CUSTOMER", "ESCALATED", "RESOLVED", "CLOSED"
    );
    private static final Set<String> VALID_PRIORITIES = Set.of("LOW", "MEDIUM", "HIGH", "URGENT");
    private static final Set<String> VALID_CATEGORIES = Set.of(
            "BILLING", "TECHNICAL", "ACCOUNT_ACCESS", "INTERVIEWS", "ASSESSMENTS", "PRIVACY", "OTHER"
    );
    private static final Set<String> ALLOWED_EXT = Set.of(".pdf", ".png", ".jpg", ".jpeg", ".txt", ".log", ".csv");
    private static final long MAX_ATTACHMENT_BYTES = 5L * 1024L * 1024L;

    public record CreateTicketRequest(
            Long organizationId,
            String category,
            @NotBlank String subject,
            @NotBlank String description,
            String priority
    ) {}

    public record UpdateTicketRequest(
            String status,
            String priority,
            String assignedToEmail
    ) {}

    public record CreateMessageRequest(
            @NotBlank String messageBody,
            boolean internalNote
    ) {}

    public record TicketDto(
            Long id, String ticketNumber, Long organizationId, String organizationName,
            String createdByEmail, String assignedToEmail, String category, String subject,
            String description, String priority, String status, Instant resolvedAt,
            Instant closedAt, Instant createdAt, Instant updatedAt
    ) {}

    public record SupportMessageDto(
            Long id, Long ticketId, String senderEmail, String messageBody,
            boolean internalNote, String attachmentName, String attachmentUrl,
            Long attachmentSizeBytes, Instant createdAt
    ) {}

    private final SupportTicketRepository ticketRepository;
    private final SupportMessageRepository messageRepository;
    private final TenantAccessService tenantAccess;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final Path supportUploadDir;

    public SupportService(
            SupportTicketRepository ticketRepository,
            SupportMessageRepository messageRepository,
            TenantAccessService tenantAccess,
            UserRepository userRepository,
            NotificationService notificationService,
            @Value("${app.upload.dir:uploads}") String uploadDir) {
        this.ticketRepository = ticketRepository;
        this.messageRepository = messageRepository;
        this.tenantAccess = tenantAccess;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.supportUploadDir = Paths.get(uploadDir).toAbsolutePath().normalize().resolve("support").normalize();
    }

    @Transactional
    public TicketDto createTicket(String email, CreateTicketRequest req) {
        User creator = tenantAccess.getUser(email);
        Organization org;
        if (req.organizationId() != null) {
            org = tenantAccess.requireMember(creator, req.organizationId());
        } else {
            List<OrganizationMembership> memberships = tenantAccess.getActiveMemberships(creator.getId());
            org = !memberships.isEmpty()
                    ? memberships.get(0).getOrganization()
                    : tenantAccess.requireOrganization(1L);
        }

        String category = req.category() != null ? req.category().trim().toUpperCase() : "TECHNICAL";
        if (!VALID_CATEGORIES.contains(category)) category = "OTHER";

        String priority = req.priority() != null ? req.priority().trim().toUpperCase() : "MEDIUM";
        if (!VALID_PRIORITIES.contains(priority)) priority = "MEDIUM";

        SupportTicket ticket = new SupportTicket();
        ticket.setOrganization(org);
        ticket.setCreatedBy(creator);
        ticket.setTicketNumber("SUP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        ticket.setCategory(category);
        ticket.setSubject(req.subject().trim());
        ticket.setDescription(req.description().trim());
        ticket.setPriority(priority);
        ticket.setStatus("OPEN");
        ticket.setCreatedAt(Instant.now());
        ticket.setUpdatedAt(Instant.now());
        ticket = ticketRepository.save(ticket);

        tenantAccess.recordAudit(org, creator.getEmail(), "CREATE_SUPPORT_TICKET", "SUPPORT_TICKET", ticket.getTicketNumber());
        return toDto(ticket);
    }

    @Transactional(readOnly = true)
    public List<TicketDto> listTickets(String email, Long organizationId, String status, String priority, String search) {
        User user = tenantAccess.getUser(email);
        boolean isAgent = tenantAccess.isSupportAgent(user);

        List<SupportTicket> base;
        if (organizationId != null) {
            tenantAccess.requireMemberOrAuditedAdmin(user, organizationId, "List organization support tickets");
            base = ticketRepository.findByOrganizationIdOrderByCreatedAtDesc(organizationId);
        } else if (isAgent) {
            base = ticketRepository.findAllByOrderByCreatedAtDesc();
        } else {
            List<OrganizationMembership> memberships = tenantAccess.getActiveMemberships(user.getId());
            if (!memberships.isEmpty()) {
                Set<Long> orgIds = memberships.stream().map(m -> m.getOrganization().getId()).collect(java.util.stream.Collectors.toSet());
                base = ticketRepository.findAllByOrderByCreatedAtDesc().stream()
                        .filter(t -> orgIds.contains(t.getOrganization().getId())
                                || (t.getCreatedBy() != null && t.getCreatedBy().getId().equals(user.getId())))
                        .toList();
            } else {
                base = ticketRepository.findByCreatedByIdOrderByCreatedAtDesc(user.getId());
            }
        }

        return base.stream()
                .filter(t -> status == null || status.isBlank() || "ALL".equalsIgnoreCase(status) || status.equalsIgnoreCase(t.getStatus()))
                .filter(t -> priority == null || priority.isBlank() || "ALL".equalsIgnoreCase(priority) || priority.equalsIgnoreCase(t.getPriority()))
                .filter(t -> {
                    if (search == null || search.isBlank()) return true;
                    String q = search.trim().toLowerCase();
                    return t.getSubject().toLowerCase().contains(q)
                            || (t.getTicketNumber() != null && t.getTicketNumber().toLowerCase().contains(q))
                            || t.getDescription().toLowerCase().contains(q);
                })
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public TicketDto getTicket(String email, Long ticketId) {
        User user = tenantAccess.getUser(email);
        SupportTicket ticket = requireAuthorizedTicket(user, ticketId);
        return toDto(ticket);
    }

    @Transactional
    public TicketDto updateTicket(String email, Long ticketId, UpdateTicketRequest req) {
        User user = tenantAccess.getUser(email);
        SupportTicket ticket = requireAuthorizedTicket(user, ticketId);
        boolean isAgent = tenantAccess.isSupportAgent(user);

        if (req.assignedToEmail() != null) {
            if (!isAgent) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Only support agents can assign tickets");
            }
            User agent = userRepository.findByEmail(req.assignedToEmail().trim().toLowerCase())
                    .orElseThrow(() -> new ResourceNotFoundException("Agent not found"));
            ticket.setAssignedTo(agent);
        }

        if (req.priority() != null && !req.priority().isBlank()) {
            String p = req.priority().trim().toUpperCase();
            if (!VALID_PRIORITIES.contains(p)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid priority: " + p);
            }
            ticket.setPriority(p);
        }

        if (req.status() != null && !req.status().isBlank()) {
            String nextStatus = req.status().trim().toUpperCase();
            if (!VALID_STATUSES.contains(nextStatus)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid ticket status: " + nextStatus);
            }
            if (!isAgent && !"CLOSED".equals(nextStatus) && !"OPEN".equals(nextStatus)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Only support agents can move tickets to " + nextStatus);
            }
            ticket.setStatus(nextStatus);
            if ("RESOLVED".equals(nextStatus)) ticket.setResolvedAt(Instant.now());
            if ("CLOSED".equals(nextStatus)) ticket.setClosedAt(Instant.now());
        }

        ticket.setUpdatedAt(Instant.now());
        ticket = ticketRepository.save(ticket);

        if (ticket.getCreatedBy() != null && !ticket.getCreatedBy().getId().equals(user.getId())) {
            notificationService.createNotification(
                    ticket.getCreatedBy(),
                    "Ticket Updated: " + ticket.getTicketNumber(),
                    "Status is now " + ticket.getStatus() + " (" + ticket.getSubject() + ")",
                    "SUPPORT",
                    String.valueOf(ticket.getId())
            );
        }

        tenantAccess.recordAudit(ticket.getOrganization(), user.getEmail(), "UPDATE_SUPPORT_TICKET:" + ticket.getStatus(), "SUPPORT_TICKET", String.valueOf(ticketId));
        return toDto(ticket);
    }

    @Transactional(readOnly = true)
    public List<SupportMessageDto> getMessages(String email, Long ticketId) {
        User user = tenantAccess.getUser(email);
        SupportTicket ticket = requireAuthorizedTicket(user, ticketId);
        boolean isAgent = tenantAccess.isSupportAgent(user);

        return messageRepository.findByTicketIdOrderByCreatedAtAsc(ticket.getId()).stream()
                .filter(m -> isAgent || !m.isInternalNote())
                .map(this::toMessageDto)
                .toList();
    }

    @Transactional
    public SupportMessageDto addMessage(String email, Long ticketId, CreateMessageRequest req) {
        User user = tenantAccess.getUser(email);
        SupportTicket ticket = requireAuthorizedTicket(user, ticketId);
        boolean isAgent = tenantAccess.isSupportAgent(user);

        if (req.internalNote() && !isAgent) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only support agents can post internal notes");
        }

        SupportMessage msg = new SupportMessage();
        msg.setTicket(ticket);
        msg.setSender(user);
        msg.setSenderEmail(user.getEmail());
        msg.setMessageBody(req.messageBody().trim());
        msg.setInternalNote(req.internalNote());
        msg = messageRepository.save(msg);

        if (!req.internalNote() && isAgent && "OPEN".equalsIgnoreCase(ticket.getStatus())) {
            ticket.setStatus("WAITING_FOR_CUSTOMER");
        }
        ticket.setUpdatedAt(Instant.now());
        ticketRepository.save(ticket);

        if (!req.internalNote() && ticket.getCreatedBy() != null && !ticket.getCreatedBy().getId().equals(user.getId())) {
            notificationService.createNotification(
                    ticket.getCreatedBy(),
                    "New Support Reply on " + ticket.getTicketNumber(),
                    req.messageBody().length() > 100 ? req.messageBody().substring(0, 100) : req.messageBody(),
                    "SUPPORT",
                    String.valueOf(ticket.getId())
            );
        }

        return toMessageDto(msg);
    }

    @Transactional
    public SupportMessageDto uploadAttachment(String email, Long ticketId, MultipartFile file, String note) {
        User user = tenantAccess.getUser(email);
        SupportTicket ticket = requireAuthorizedTicket(user, ticketId);
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Attachment file must not be empty");
        }
        if (file.getSize() > MAX_ATTACHMENT_BYTES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Attachment exceeds 5MB limit");
        }
        String orig = file.getOriginalFilename() != null ? Paths.get(file.getOriginalFilename()).getFileName().toString() : "attachment.txt";
        String ext = orig.contains(".") ? orig.substring(orig.lastIndexOf(".")).toLowerCase() : "";
        if (!ALLOWED_EXT.contains(ext)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported attachment type: " + ext);
        }

        try {
            Files.createDirectories(supportUploadDir);
            String stored = "t" + ticketId + "-" + UUID.randomUUID() + ext;
            Path dest = supportUploadDir.resolve(stored).normalize();
            if (!dest.startsWith(supportUploadDir)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid attachment path");
            }
            file.transferTo(dest);

            SupportMessage msg = new SupportMessage();
            msg.setTicket(ticket);
            msg.setSender(user);
            msg.setSenderEmail(user.getEmail());
            msg.setMessageBody(note != null && !note.isBlank() ? note.trim() : "Uploaded attachment: " + orig);
            msg.setAttachmentName(orig);
            msg.setAttachmentUrl("/api/v1/support/tickets/" + ticketId + "/attachments/" + stored);
            msg.setAttachmentSizeBytes(file.getSize());
            msg = messageRepository.save(msg);
            return toMessageDto(msg);
        } catch (IOException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save ticket attachment");
        }
    }

    @Transactional(readOnly = true)
    public Resource loadAttachment(String email, Long ticketId, String fileName) {
        User user = tenantAccess.getUser(email);
        requireAuthorizedTicket(user, ticketId);
        if (fileName == null || !fileName.matches("^[a-zA-Z0-9._-]+$")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid filename");
        }
        try {
            Path resolved = supportUploadDir.resolve(fileName).normalize();
            if (!resolved.startsWith(supportUploadDir) || !Files.exists(resolved)) {
                throw new ResourceNotFoundException("Attachment not found");
            }
            return new UrlResource(resolved.toUri());
        } catch (ResourceNotFoundException e) {
            throw e;
        } catch (Exception e) {
            throw new ResourceNotFoundException("Attachment not found");
        }
    }

    private SupportTicket requireAuthorizedTicket(User user, Long ticketId) {
        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Support ticket not found"));
        if (tenantAccess.isSupportAgent(user)) {
            return ticket;
        }
        boolean isCreator = ticket.getCreatedBy() != null && ticket.getCreatedBy().getId().equals(user.getId());
        if (isCreator) {
            return ticket;
        }
        List<OrganizationMembership> memberships = tenantAccess.getActiveMemberships(user.getId());
        boolean isSameOrg = memberships.stream()
                .anyMatch(m -> m.getOrganization().getId().equals(ticket.getOrganization().getId()));
        if (isSameOrg && ticket.getOrganization().getId() != 1L) {
            return ticket;
        }
        if (isSameOrg && memberships.stream().anyMatch(m -> "ORG_ADMIN".equalsIgnoreCase(m.getRole()))) {
            return ticket;
        }
        throw new ApiException(HttpStatus.FORBIDDEN, "You do not have permission to access this support ticket");
    }

    private TicketDto toDto(SupportTicket t) {
        return new TicketDto(
                t.getId(),
                t.getTicketNumber() != null ? t.getTicketNumber() : "SUP-" + t.getId(),
                t.getOrganization().getId(),
                t.getOrganization().getName(),
                t.getCreatedBy() != null ? t.getCreatedBy().getEmail() : null,
                t.getAssignedTo() != null ? t.getAssignedTo().getEmail() : null,
                t.getCategory(),
                t.getSubject(),
                t.getDescription(),
                t.getPriority(),
                t.getStatus(),
                t.getResolvedAt(),
                t.getClosedAt(),
                t.getCreatedAt(),
                t.getUpdatedAt()
        );
    }

    private SupportMessageDto toMessageDto(SupportMessage m) {
        return new SupportMessageDto(
                m.getId(), m.getTicket().getId(), m.getSenderEmail(), m.getMessageBody(),
                m.isInternalNote(), m.getAttachmentName(), m.getAttachmentUrl(),
                m.getAttachmentSizeBytes(), m.getCreatedAt()
        );
    }
}
