package com.hireflow.enterprise.service;

import com.hireflow.auth.entity.Role;
import com.hireflow.auth.entity.User;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.enterprise.entity.AuditLog;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.entity.OrganizationMembership;
import com.hireflow.enterprise.repository.AuditLogRepository;
import com.hireflow.enterprise.repository.OrganizationMembershipRepository;
import com.hireflow.enterprise.repository.OrganizationRepository;
import com.hireflow.user.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * Centralized multi-tenant access enforcement and audit-trail service.
 */
@Service
public class TenantAccessService {

    private final UserService userService;
    private final OrganizationRepository organizationRepository;
    private final OrganizationMembershipRepository membershipRepository;
    private final AuditLogRepository auditLogRepository;

    public TenantAccessService(
            UserService userService,
            OrganizationRepository organizationRepository,
            OrganizationMembershipRepository membershipRepository,
            AuditLogRepository auditLogRepository) {
        this.userService = userService;
        this.organizationRepository = organizationRepository;
        this.membershipRepository = membershipRepository;
        this.auditLogRepository = auditLogRepository;
    }

    public User getUser(String email) {
        return userService.getAuthenticatedUser(email);
    }

    public boolean isPlatformAdmin(User user) {
        return user.getRoles().stream()
                .map(Role::getName)
                .anyMatch("ADMIN"::equalsIgnoreCase);
    }

    public boolean isSupportAgent(User user) {
        return user.getRoles().stream()
                .map(Role::getName)
                .anyMatch(r -> "SUPPORT_AGENT".equalsIgnoreCase(r) || "ADMIN".equalsIgnoreCase(r));
    }

    @Transactional(readOnly = true)
    public List<OrganizationMembership> getActiveMemberships(Long userId) {
        return membershipRepository.findByUserIdAndStatusOrderByJoinedAtAsc(userId, "ACTIVE");
    }

    @Transactional(readOnly = true)
    public Organization requireOrganization(Long organizationId) {
        return organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
    }

    /**
     * Resolves an explicit organizationId or the user's primary active organization membership.
     */
    @Transactional(readOnly = true)
    public Organization resolveOrganization(User user, Long requestedOrgId) {
        if (requestedOrgId != null) {
            return requireOrganization(requestedOrgId);
        }
        List<OrganizationMembership> memberships = getActiveMemberships(user.getId());
        if (!memberships.isEmpty()) {
            return memberships.get(0).getOrganization();
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "No active organization membership found. Complete organization onboarding first.");
    }

    /**
     * Enforces strict tenant membership. Platform ADMIN operational access is rejected unless
     * explicitly permitted with an audit reason via requireMemberOrAuditedAdmin.
     */
    @Transactional(readOnly = true)
    public Organization requireMember(User user, Long organizationId) {
        Organization org = requireOrganization(organizationId);
        if (!membershipRepository.existsByOrganizationIdAndUserIdAndStatus(organizationId, user.getId(), "ACTIVE")) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You do not have access to this organization");
        }
        return org;
    }

    @Transactional
    public Organization requireMemberOrAuditedAdmin(User user, Long organizationId, String operationalReason) {
        Organization org = requireOrganization(organizationId);
        if (membershipRepository.existsByOrganizationIdAndUserIdAndStatus(organizationId, user.getId(), "ACTIVE")) {
            return org;
        }
        if (isPlatformAdmin(user)) {
            if (operationalReason == null || operationalReason.isBlank()) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Platform admin access to tenant resources requires an operational reason");
            }
            recordAudit(org, user.getEmail(), "ADMIN_OPERATIONAL_ACCESS:" + operationalReason.trim(), "ORGANIZATION", String.valueOf(organizationId));
            return org;
        }
        throw new ApiException(HttpStatus.FORBIDDEN, "You do not have access to this organization");
    }

    @Transactional(readOnly = true)
    public Organization requireOrgRole(User user, Long organizationId, Set<String> allowedOrgRoles) {
        Organization org = requireMember(user, organizationId);
        OrganizationMembership membership = membershipRepository.findByOrganizationIdAndUserId(organizationId, user.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Membership not found"));
        String memberRole = membership.getRole().toUpperCase();
        boolean hasOrgRole = allowedOrgRoles.contains(memberRole);
        boolean isGlobalAdmin = isPlatformAdmin(user);
        if (!hasOrgRole && !isGlobalAdmin) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Insufficient organization permissions for this operation");
        }
        return org;
    }

    @Transactional
    public void recordAudit(Organization org, String actorEmail, String action, String resourceType, String resourceId) {
        AuditLog log = new AuditLog();
        log.setOrganization(org);
        log.setActorEmail(actorEmail);
        log.setAction(action);
        log.setResourceType(resourceType);
        log.setResourceId(resourceId);
        auditLogRepository.save(log);
    }
}
