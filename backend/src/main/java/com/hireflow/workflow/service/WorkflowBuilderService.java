package com.hireflow.workflow.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hireflow.auth.entity.User;
import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.enterprise.entity.Organization;
import com.hireflow.enterprise.service.TenantAccessService;
import com.hireflow.workflow.dto.WorkflowPhase18Dtos.*;
import com.hireflow.workflow.entity.*;
import com.hireflow.workflow.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;

@Service
public class WorkflowBuilderService {

    private static final Set<String> BUILDER_ROLES = Set.of("ORG_ADMIN", "RECRUITER", "HIRING_MANAGER", "ADMIN");

    private final RecruitmentWorkflowRepository workflowRepo;
    private final WorkflowVersionRepository versionRepo;
    private final WorkflowNodeRepository nodeRepo;
    private final WorkflowConnectionRepository connRepo;
    private final WorkflowRuleRepository ruleRepo;
    private final WorkflowExecutionRecordRepository runRepo;
    private final TenantAccessService tenantAccess;
    private final WorkflowGovernanceService governance;
    private final ObjectMapper objectMapper;

    public WorkflowBuilderService(
            RecruitmentWorkflowRepository workflowRepo,
            WorkflowVersionRepository versionRepo,
            WorkflowNodeRepository nodeRepo,
            WorkflowConnectionRepository connRepo,
            WorkflowRuleRepository ruleRepo,
            WorkflowExecutionRecordRepository runRepo,
            TenantAccessService tenantAccess,
            WorkflowGovernanceService governance,
            ObjectMapper objectMapper) {
        this.workflowRepo = workflowRepo;
        this.versionRepo = versionRepo;
        this.nodeRepo = nodeRepo;
        this.connRepo = connRepo;
        this.ruleRepo = ruleRepo;
        this.runRepo = runRepo;
        this.tenantAccess = tenantAccess;
        this.governance = governance;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<WorkflowSummaryDto> listWorkflows(String actorEmail, Long orgId, String status) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());

        List<RecruitmentWorkflow> list = (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status))
                ? workflowRepo.findByOrganizationIdAndStatusOrderByUpdatedAtDesc(org.getId(), status.trim().toUpperCase(Locale.ROOT))
                : workflowRepo.findByOrganizationIdOrderByUpdatedAtDesc(org.getId());

        return list.stream().map(this::toSummaryDto).toList();
    }

    @Transactional(readOnly = true)
    public WorkflowDetailDto getWorkflowDetail(String actorEmail, Long workflowId, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());

        RecruitmentWorkflow wf = workflowRepo.findByIdAndOrganizationId(workflowId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Workflow not found in organization"));

        List<WorkflowVersion> versions = versionRepo.findByWorkflowIdAndOrganizationIdOrderByVersionNumberDesc(wf.getId(), org.getId());
        List<VersionDto> versionDtos = versions.stream().map(v -> toVersionDto(v, org.getId())).toList();

        VersionDto targetVersion = versionDtos.stream()
                .filter(v -> v.versionNumber() == wf.getActiveVersion())
                .findFirst()
                .orElse(versionDtos.isEmpty() ? null : versionDtos.get(0));

        ValidationResultDto validation = targetVersion != null
                ? validateGraph(org.getId(), toNodeInputs(targetVersion.nodes()), toConnInputs(targetVersion.connections()))
                : new ValidationResultDto(false, List.of("Workflow has no versions"), List.of(), 0, 0);

        return new WorkflowDetailDto(toSummaryDto(wf), targetVersion, versionDtos, validation);
    }

    @Transactional
    public WorkflowDetailDto createWorkflow(String actorEmail, CreateWorkflowRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), BUILDER_ROLES);

        if (req.name() == null || req.name().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Workflow name is required");
        }
        governance.assertSafeText("workflow.name", req.name());

        RecruitmentWorkflow wf = new RecruitmentWorkflow();
        wf.setOrganizationId(org.getId());
        wf.setName(req.name().trim());
        wf.setSlug(uniqueSlug(org.getId(), req.name().trim()));
        wf.setDescription(req.description() != null ? req.description().trim() : "");
        wf.setCategory(req.category() != null && !req.category().isBlank() ? req.category().trim().toUpperCase(Locale.ROOT) : "HIRING_PIPELINE");
        wf.setDefaultJobType(req.defaultJobType() != null ? req.defaultJobType().trim().toUpperCase(Locale.ROOT) : "FULL_TIME");
        wf.setStatus("DRAFT");
        wf.setActiveVersion(1);
        wf.setCreatedByEmail(actorEmail);
        wf.setUpdatedByEmail(actorEmail);
        wf = workflowRepo.save(wf);

        WorkflowVersion v1 = new WorkflowVersion();
        v1.setWorkflowId(wf.getId());
        v1.setOrganizationId(org.getId());
        v1.setVersionNumber(1);
        v1.setStatus("DRAFT");
        v1.setChangeNotes("Initial draft");
        v1 = versionRepo.save(v1);

        List<NodeInput> initialNodes = (req.nodes() != null && !req.nodes().isEmpty())
                ? req.nodes()
                : defaultStarterNodes();
        List<ConnectionInput> initialConns = (req.connections() != null && !req.connections().isEmpty())
                ? req.connections()
                : defaultStarterConnections();

        saveNodesAndConnections(org.getId(), actorEmail, v1, initialNodes, initialConns);

        governance.recordAudit(org.getId(), actorEmail, "WORKFLOW", "WORKFLOW_CREATED", "RECRUITMENT_WORKFLOW",
                String.valueOf(wf.getId()), "INFO", "Created workflow '" + wf.getName() + "' (DRAFT v1)");
        return getWorkflowDetail(actorEmail, wf.getId(), org.getId());
    }

    @Transactional
    public WorkflowDetailDto saveDraft(String actorEmail, Long workflowId, SaveDraftRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), BUILDER_ROLES);

        RecruitmentWorkflow wf = workflowRepo.findByIdAndOrganizationId(workflowId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Workflow not found in organization"));
        if ("ARCHIVED".equals(wf.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Archived workflows cannot be edited; duplicate it first");
        }

        if (req.name() != null && !req.name().isBlank()) {
            governance.assertSafeText("workflow.name", req.name());
            wf.setName(req.name().trim());
        }
        if (req.description() != null) {
            wf.setDescription(req.description().trim());
        }
        wf.setUpdatedByEmail(actorEmail);

        // Enforce version immutability: never mutate a PUBLISHED version in place; fork a new DRAFT version instead.
        WorkflowVersion draft = versionRepo.findByWorkflowIdAndOrganizationIdAndVersionNumber(wf.getId(), org.getId(), wf.getActiveVersion())
                .orElse(null);

        if (draft == null || "PUBLISHED".equals(draft.getStatus())) {
            int nextVersionNum = versionRepo.findByWorkflowIdAndOrganizationIdOrderByVersionNumberDesc(wf.getId(), org.getId())
                    .stream().mapToInt(WorkflowVersion::getVersionNumber).max().orElse(0) + 1;
            WorkflowVersion newDraft = new WorkflowVersion();
            newDraft.setWorkflowId(wf.getId());
            newDraft.setOrganizationId(org.getId());
            newDraft.setVersionNumber(nextVersionNum);
            newDraft.setStatus("DRAFT");
            newDraft.setChangeNotes(req.changeNotes() != null ? req.changeNotes().trim() : "Draft edit from v" + wf.getActiveVersion());
            draft = versionRepo.save(newDraft);
            wf.setActiveVersion(nextVersionNum);
        } else if (req.changeNotes() != null) {
            draft.setChangeNotes(req.changeNotes().trim());
        }
        workflowRepo.save(wf);

        saveNodesAndConnections(org.getId(), actorEmail, draft,
                req.nodes() != null ? req.nodes() : List.of(),
                req.connections() != null ? req.connections() : List.of());

        governance.recordAudit(org.getId(), actorEmail, "WORKFLOW", "WORKFLOW_DRAFT_SAVED", "WORKFLOW_VERSION",
                String.valueOf(draft.getId()), "INFO",
                "Saved draft v" + draft.getVersionNumber() + " for workflow #" + wf.getId());
        return getWorkflowDetail(actorEmail, wf.getId(), org.getId());
    }

    @Transactional
    public WorkflowDetailDto publishWorkflow(String actorEmail, Long workflowId, PublishWorkflowRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req != null ? req.organizationId() : null);
        tenantAccess.requireOrgRole(actor, org.getId(), BUILDER_ROLES);

        RecruitmentWorkflow wf = workflowRepo.findByIdAndOrganizationId(workflowId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Workflow not found in organization"));
        if ("ARCHIVED".equals(wf.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot publish an archived workflow");
        }

        WorkflowVersion version = versionRepo.findByWorkflowIdAndOrganizationIdAndVersionNumber(
                        wf.getId(), org.getId(), wf.getActiveVersion())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "No active version found to publish"));

        List<WorkflowNode> nodes = nodeRepo.findByWorkflowVersionIdAndOrganizationIdOrderByStageOrderAscIdAsc(version.getId(), org.getId());
        List<WorkflowConnection> conns = connRepo.findByWorkflowVersionIdAndOrganizationIdOrderByPriorityOrderAscIdAsc(version.getId(), org.getId());

        ValidationResultDto val = validateGraph(org.getId(), toNodeInputsFromEntities(nodes), toConnInputsFromEntities(conns));
        if (!val.valid()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Workflow validation failed: " + String.join("; ", val.errors()));
        }

        // Supersede previous published version records while preserving immutable snapshot rows
        versionRepo.findByWorkflowIdAndOrganizationIdOrderByVersionNumberDesc(wf.getId(), org.getId()).forEach(v -> {
            if (!v.getId().equals(version.getId()) && "PUBLISHED".equals(v.getStatus())) {
                v.setStatus("SUPERSEDED");
                versionRepo.save(v);
            }
        });

        version.setStatus("PUBLISHED");
        version.setValid(true);
        version.setValidationSummary("Validated " + val.nodeCount() + " stages, " + val.connectionCount() + " transitions");
        version.setDefinitionChecksum(computeChecksum(nodes, conns));
        version.setPublishedAt(Instant.now());
        version.setPublishedByEmail(actorEmail);
        if (req != null && req.changeNotes() != null && !req.changeNotes().isBlank()) {
            version.setChangeNotes(req.changeNotes().trim());
        }
        versionRepo.save(version);

        wf.setPublishedVersion(version.getVersionNumber());
        if (req == null || req.activate() == null || Boolean.TRUE.equals(req.activate())) {
            wf.setStatus("ACTIVE");
        }
        wf.setUpdatedByEmail(actorEmail);
        workflowRepo.save(wf);

        governance.recordAudit(org.getId(), actorEmail, "WORKFLOW", "WORKFLOW_PUBLISHED", "WORKFLOW_VERSION",
                String.valueOf(version.getId()), "INFO",
                "Published workflow #" + wf.getId() + " version v" + version.getVersionNumber());
        return getWorkflowDetail(actorEmail, wf.getId(), org.getId());
    }

    @Transactional
    public WorkflowDetailDto duplicateWorkflow(String actorEmail, Long workflowId, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), BUILDER_ROLES);

        RecruitmentWorkflow src = workflowRepo.findByIdAndOrganizationId(workflowId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Workflow not found in organization"));
        WorkflowVersion srcVer = versionRepo.findByWorkflowIdAndOrganizationIdAndVersionNumber(
                        src.getId(), org.getId(), src.getActiveVersion())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Source workflow has no versions"));

        List<WorkflowNode> nodes = nodeRepo.findByWorkflowVersionIdAndOrganizationIdOrderByStageOrderAscIdAsc(srcVer.getId(), org.getId());
        List<WorkflowConnection> conns = connRepo.findByWorkflowVersionIdAndOrganizationIdOrderByPriorityOrderAscIdAsc(srcVer.getId(), org.getId());

        CreateWorkflowRequest copyReq = new CreateWorkflowRequest(
                org.getId(),
                src.getName() + " (Copy)",
                src.getDescription(),
                src.getCategory(),
                src.getDefaultJobType(),
                toNodeInputsFromEntities(nodes),
                toConnInputsFromEntities(conns)
        );
        return createWorkflow(actorEmail, copyReq);
    }

    @Transactional
    public WorkflowSummaryDto updateStatus(String actorEmail, Long workflowId, Long orgId, String nextStatus) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), BUILDER_ROLES);

        RecruitmentWorkflow wf = workflowRepo.findByIdAndOrganizationId(workflowId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Workflow not found in organization"));

        String norm = nextStatus != null ? nextStatus.trim().toUpperCase(Locale.ROOT) : "";
        if (!Set.of("ACTIVE", "INACTIVE", "ARCHIVED", "DRAFT").contains(norm)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid workflow status: " + norm);
        }
        if ("ACTIVE".equals(norm) && wf.getPublishedVersion() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Publish a validated workflow version before activating");
        }
        wf.setStatus(norm);
        if ("ARCHIVED".equals(norm)) {
            wf.setArchivedAt(Instant.now());
        }
        wf.setUpdatedByEmail(actorEmail);
        wf = workflowRepo.save(wf);

        governance.recordAudit(org.getId(), actorEmail, "WORKFLOW", "WORKFLOW_STATUS_CHANGED", "RECRUITMENT_WORKFLOW",
                String.valueOf(wf.getId()), "INFO", "Changed status to " + norm);
        return toSummaryDto(wf);
    }

    @Transactional(readOnly = true)
    public ValidationResultDto previewValidation(String actorEmail, Long orgId, SaveDraftRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), BUILDER_ROLES);
        return validateGraph(org.getId(),
                req.nodes() != null ? req.nodes() : List.of(),
                req.connections() != null ? req.connections() : List.of());
    }

    // --- Automation Rules CRUD ---
    @Transactional(readOnly = true)
    public List<WorkflowRuleDto> listRules(String actorEmail, Long orgId) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireMember(actor, org.getId());
        return ruleRepo.findByOrganizationIdOrderByPriorityOrderAscCreatedAtDesc(org.getId()).stream()
                .map(this::toRuleDto)
                .toList();
    }

    @Transactional
    public WorkflowRuleDto createRule(String actorEmail, SaveRuleRequest req) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, req.organizationId());
        tenantAccess.requireOrgRole(actor, org.getId(), BUILDER_ROLES);

        if (req.name() == null || req.name().isBlank() || req.triggerEvent() == null || req.triggerEvent().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Rule name and trigger event are required");
        }
        governance.assertSafeText("rule.name", req.name());
        governance.validateRuleAction(req.actionType());
        governance.validateCondition(org.getId(), actorEmail, req.conditionField(), req.conditionOperator(), req.conditionValue());

        if (req.workflowId() != null) {
            workflowRepo.findByIdAndOrganizationId(req.workflowId(), org.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Linked workflow not found in organization"));
        }

        WorkflowRule rule = new WorkflowRule();
        rule.setOrganizationId(org.getId());
        rule.setWorkflowId(req.workflowId());
        rule.setName(req.name().trim());
        rule.setRuleCategory(req.ruleCategory() != null ? req.ruleCategory().trim().toUpperCase(Locale.ROOT) : "APPLICATION_ROUTING");
        rule.setTriggerEvent(req.triggerEvent().trim().toUpperCase(Locale.ROOT));
        rule.setConditionField(req.conditionField() != null ? req.conditionField().trim() : null);
        rule.setConditionOperator(req.conditionOperator() != null ? req.conditionOperator().trim().toUpperCase(Locale.ROOT) : null);
        rule.setConditionValue(req.conditionValue() != null ? req.conditionValue().trim() : null);
        rule.setActionType(req.actionType().trim().toUpperCase(Locale.ROOT));
        rule.setActionConfigJson(writeJson(req.actionConfig() != null ? req.actionConfig() : Map.of()));
        rule.setRequiresHumanApproval(req.requiresHumanApproval() == null || Boolean.TRUE.equals(req.requiresHumanApproval()));
        rule.setPriorityOrder(req.priorityOrder() != null ? Math.max(1, req.priorityOrder()) : 1);
        rule.setEnabled(req.enabled() == null || Boolean.TRUE.equals(req.enabled()));
        rule.setCreatedByEmail(actorEmail);
        rule = ruleRepo.save(rule);

        governance.recordAudit(org.getId(), actorEmail, "RULE", "RULE_CREATED", "WORKFLOW_RULE",
                String.valueOf(rule.getId()), "INFO",
                "Created rule '" + rule.getName() + "' on " + rule.getTriggerEvent() + " -> " + rule.getActionType());
        return toRuleDto(rule);
    }

    @Transactional
    public WorkflowRuleDto toggleRule(String actorEmail, Long ruleId, Long orgId, boolean enabled) {
        User actor = tenantAccess.getUser(actorEmail);
        Organization org = tenantAccess.resolveOrganization(actor, orgId);
        tenantAccess.requireOrgRole(actor, org.getId(), BUILDER_ROLES);

        WorkflowRule rule = ruleRepo.findByIdAndOrganizationId(ruleId, org.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Workflow rule not found in organization"));
        rule.setEnabled(enabled);
        rule = ruleRepo.save(rule);
        governance.recordAudit(org.getId(), actorEmail, "RULE", "RULE_TOGGLED", "WORKFLOW_RULE",
                String.valueOf(rule.getId()), "INFO", "Set rule enabled=" + enabled);
        return toRuleDto(rule);
    }

    // --- Graph Validation & Serialization Helpers ---
    public ValidationResultDto validateGraph(Long orgId, List<NodeInput> nodes, List<ConnectionInput> connections) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (nodes == null || nodes.isEmpty()) {
            errors.add("Workflow must contain at least START and END stages");
            return new ValidationResultDto(false, errors, warnings, 0, 0);
        }

        Map<String, NodeInput> byKey = new LinkedHashMap<>();
        int startCount = 0;
        int endCount = 0;
        boolean hasHumanGate = false;

        for (NodeInput n : nodes) {
            if (n.nodeKey() == null || n.nodeKey().isBlank()) {
                errors.add("Every stage node must specify a nodeKey");
                continue;
            }
            if (byKey.containsKey(n.nodeKey())) {
                errors.add("Duplicate nodeKey detected: " + n.nodeKey());
            }
            byKey.put(n.nodeKey(), n);
            try {
                String type = governance.validateNodeType(n.nodeType());
                if ("START".equals(type)) startCount++;
                if ("END".equals(type)) endCount++;
                if ("MANUAL_DECISION".equals(type) || "APPROVAL".equals(type)) hasHumanGate = true;
            } catch (ApiException ex) {
                errors.add(ex.getMessage());
            }
        }

        if (startCount != 1) errors.add("Workflow must contain exactly 1 START node (found " + startCount + ")");
        if (endCount < 1) errors.add("Workflow must contain at least 1 END node");
        if (!hasHumanGate) {
            warnings.add("Consider adding an APPROVAL or MANUAL_DECISION stage to enforce human hiring governance.");
        }

        Map<String, List<String>> adj = new HashMap<>();
        if (connections != null) {
            for (ConnectionInput c : connections) {
                if (!byKey.containsKey(c.sourceNodeKey()) || !byKey.containsKey(c.targetNodeKey())) {
                    errors.add("Invalid connection from '" + c.sourceNodeKey() + "' to '" + c.targetNodeKey() + "'");
                    continue;
                }
                if (c.sourceNodeKey().equals(c.targetNodeKey())) {
                    errors.add("Self-loop connection not allowed on node: " + c.sourceNodeKey());
                    continue;
                }
                adj.computeIfAbsent(c.sourceNodeKey(), k -> new ArrayList<>()).add(c.targetNodeKey());
            }
        }

        if (startCount == 1) {
            String startKey = byKey.values().stream()
                    .filter(n -> "START".equalsIgnoreCase(n.nodeType()))
                    .map(NodeInput::nodeKey)
                    .findFirst().orElse(null);
            Set<String> visited = new HashSet<>();
            Deque<String> queue = new ArrayDeque<>();
            if (startKey != null) {
                queue.add(startKey);
                visited.add(startKey);
            }
            while (!queue.isEmpty()) {
                String curr = queue.poll();
                for (String nxt : adj.getOrDefault(curr, List.of())) {
                    if (visited.add(nxt)) queue.add(nxt);
                }
            }
            for (String key : byKey.keySet()) {
                if (!visited.contains(key)) {
                    errors.add("Node '" + key + "' is unreachable from START");
                }
            }
            boolean reachesEnd = byKey.values().stream()
                    .anyMatch(n -> "END".equalsIgnoreCase(n.nodeType()) && visited.contains(n.nodeKey()));
            if (!reachesEnd) {
                errors.add("No valid path exists from START to an END node");
            }
        }

        return new ValidationResultDto(errors.isEmpty(), errors, warnings, nodes.size(), connections != null ? connections.size() : 0);
    }

    private void saveNodesAndConnections(
            Long orgId, String actorEmail, WorkflowVersion version,
            List<NodeInput> nodeInputs, List<ConnectionInput> connInputs) {
        nodeRepo.deleteByWorkflowVersionIdAndOrganizationId(version.getId(), orgId);
        connRepo.deleteByWorkflowVersionIdAndOrganizationId(version.getId(), orgId);
        nodeRepo.flush();
        connRepo.flush();

        int order = 1;
        List<WorkflowNode> savedNodes = new ArrayList<>();
        for (NodeInput n : nodeInputs) {
            String nodeType = governance.validateNodeType(n.nodeType());
            governance.assertSafeText("node.label", n.label());
            governance.validateConditionList(orgId, actorEmail, n.entryConditions());
            governance.validateConditionList(orgId, actorEmail, n.exitConditions());

            WorkflowNode entity = new WorkflowNode();
            entity.setWorkflowVersionId(version.getId());
            entity.setOrganizationId(orgId);
            entity.setNodeKey(n.nodeKey().trim());
            entity.setNodeType(nodeType);
            entity.setLabel(n.label() != null && !n.label().isBlank() ? n.label().trim() : nodeType);
            entity.setDescription(n.description() != null ? n.description().trim() : "");
            entity.setStageOrder(n.stageOrder() != null ? n.stageOrder() : order);
            entity.setPositionX(n.positionX() != null ? n.positionX() : (60 + (order - 1) * 180));
            entity.setPositionY(n.positionY() != null ? n.positionY() : 120);
            entity.setAllowedRoles(n.allowedRoles() != null && !n.allowedRoles().isEmpty()
                    ? String.join(",", n.allowedRoles())
                    : "ORG_ADMIN,RECRUITER,HIRING_MANAGER");
            entity.setEntryConditionsJson(writeJson(n.entryConditions() != null ? n.entryConditions() : List.of()));
            entity.setExitConditionsJson(writeJson(n.exitConditions() != null ? n.exitConditions() : List.of()));
            entity.setActionConfigJson(writeJson(n.actionConfig() != null ? n.actionConfig() : Map.of()));
            entity.setSlaHours(n.slaHours() != null ? Math.max(1, n.slaHours()) : 48);
            entity.setTimeoutHours(n.timeoutHours() != null ? Math.max(1, n.timeoutHours()) : 72);
            entity.setMaxRetries(n.maxRetries() != null ? Math.max(0, n.maxRetries()) : 2);
            entity.setRequiresHumanDecision(Boolean.TRUE.equals(n.requiresHumanDecision())
                    || "APPROVAL".equals(nodeType) || "MANUAL_DECISION".equals(nodeType));
            savedNodes.add(nodeRepo.save(entity));
            order++;
        }

        List<WorkflowConnection> savedConns = new ArrayList<>();
        int prio = 1;
        for (ConnectionInput c : connInputs) {
            if (c.conditionRule() != null) {
                governance.validateCondition(orgId, actorEmail, c.conditionRule().field(), c.conditionRule().operator(), c.conditionRule().value());
            }
            WorkflowConnection conn = new WorkflowConnection();
            conn.setWorkflowVersionId(version.getId());
            conn.setOrganizationId(orgId);
            conn.setSourceNodeKey(c.sourceNodeKey().trim());
            conn.setTargetNodeKey(c.targetNodeKey().trim());
            conn.setConditionLabel(c.conditionLabel() != null ? c.conditionLabel().trim() : null);
            conn.setConditionRuleJson(c.conditionRule() != null ? writeJson(c.conditionRule()) : null);
            conn.setPriorityOrder(c.priorityOrder() != null ? c.priorityOrder() : prio);
            savedConns.add(connRepo.save(conn));
            prio++;
        }

        ValidationResultDto val = validateGraph(orgId, nodeInputs, connInputs);
        version.setValid(val.valid());
        version.setValidationSummary(val.valid()
                ? "Validated " + val.nodeCount() + " stages"
                : String.join("; ", val.errors()));
        version.setDefinitionChecksum(computeChecksum(savedNodes, savedConns));
        versionRepo.save(version);
    }

    private WorkflowSummaryDto toSummaryDto(RecruitmentWorkflow wf) {
        int stageCount = 0;
        Optional<WorkflowVersion> ver = versionRepo.findByWorkflowIdAndOrganizationIdAndVersionNumber(
                wf.getId(), wf.getOrganizationId(), wf.getActiveVersion());
        if (ver.isPresent()) {
            stageCount = nodeRepo.findByWorkflowVersionIdAndOrganizationIdOrderByStageOrderAscIdAsc(
                    ver.get().getId(), wf.getOrganizationId()).size();
        }
        int ruleCount = (int) ruleRepo.findByOrganizationIdOrderByPriorityOrderAscCreatedAtDesc(wf.getOrganizationId())
                .stream().filter(r -> wf.getId().equals(r.getWorkflowId())).count();
        long execCount = runRepo.findByOrganizationIdOrderByCreatedAtDesc(wf.getOrganizationId())
                .stream().filter(r -> wf.getId().equals(r.getWorkflowId())).count();
        return new WorkflowSummaryDto(
                wf.getId(), wf.getOrganizationId(), wf.getName(), wf.getSlug(), wf.getDescription(),
                wf.getCategory(), wf.getStatus(), wf.getActiveVersion(), wf.getPublishedVersion(),
                wf.getDefaultJobType(), stageCount, ruleCount, execCount, wf.getCreatedByEmail(), wf.getUpdatedAt()
        );
    }

    private VersionDto toVersionDto(WorkflowVersion v, Long orgId) {
        List<NodeDto> nodes = nodeRepo.findByWorkflowVersionIdAndOrganizationIdOrderByStageOrderAscIdAsc(v.getId(), orgId)
                .stream().map(n -> new NodeDto(
                        n.getId(), n.getNodeKey(), n.getNodeType(), n.getLabel(), n.getDescription(),
                        n.getStageOrder(), n.getPositionX(), n.getPositionY(),
                        Arrays.stream(n.getAllowedRoles().split(",")).map(String::trim).filter(s -> !s.isBlank()).toList(),
                        n.getEntryConditionsJson(), n.getExitConditionsJson(), n.getActionConfigJson(),
                        n.getSlaHours(), n.getTimeoutHours(), n.getMaxRetries(), n.isRequiresHumanDecision()
                )).toList();
        List<ConnectionDto> conns = connRepo.findByWorkflowVersionIdAndOrganizationIdOrderByPriorityOrderAscIdAsc(v.getId(), orgId)
                .stream().map(c -> new ConnectionDto(
                        c.getId(), c.getSourceNodeKey(), c.getTargetNodeKey(),
                        c.getConditionLabel(), c.getConditionRuleJson(), c.getPriorityOrder()
                )).toList();
        return new VersionDto(
                v.getId(), v.getVersionNumber(), v.getStatus(), v.getChangeNotes(),
                v.getDefinitionChecksum(), v.isValid(), v.getValidationSummary(),
                v.getPublishedAt(), v.getPublishedByEmail(), nodes, conns
        );
    }

    private WorkflowRuleDto toRuleDto(WorkflowRule r) {
        return new WorkflowRuleDto(
                r.getId(), r.getOrganizationId(), r.getWorkflowId(), r.getName(),
                r.getRuleCategory(), r.getTriggerEvent(), r.getConditionField(), r.getConditionOperator(),
                r.getConditionValue(), r.getActionType(), r.getActionConfigJson(), r.isRequiresHumanApproval(),
                r.getPriorityOrder(), r.isEnabled(), r.getUpdatedAt()
        );
    }

    private List<NodeInput> toNodeInputs(List<NodeDto> list) {
        return list.stream().map(n -> new NodeInput(
                n.nodeKey(), n.nodeType(), n.label(), n.description(), n.stageOrder(),
                n.positionX(), n.positionY(), n.allowedRoles(), List.of(), List.of(), Map.of(),
                n.slaHours(), n.timeoutHours(), n.maxRetries(), n.requiresHumanDecision()
        )).toList();
    }

    private List<ConnectionInput> toConnInputs(List<ConnectionDto> list) {
        return list.stream().map(c -> new ConnectionInput(
                c.sourceNodeKey(), c.targetNodeKey(), c.conditionLabel(), null, c.priorityOrder()
        )).toList();
    }

    private List<NodeInput> toNodeInputsFromEntities(List<WorkflowNode> list) {
        return list.stream().map(n -> new NodeInput(
                n.getNodeKey(), n.getNodeType(), n.getLabel(), n.getDescription(), n.getStageOrder(),
                n.getPositionX(), n.getPositionY(),
                Arrays.stream(n.getAllowedRoles().split(",")).map(String::trim).toList(),
                List.of(), List.of(), Map.of(),
                n.getSlaHours(), n.getTimeoutHours(), n.getMaxRetries(), n.isRequiresHumanDecision()
        )).toList();
    }

    private List<ConnectionInput> toConnInputsFromEntities(List<WorkflowConnection> list) {
        return list.stream().map(c -> new ConnectionInput(
                c.getSourceNodeKey(), c.getTargetNodeKey(), c.getConditionLabel(), null, c.getPriorityOrder()
        )).toList();
    }

    private List<NodeInput> defaultStarterNodes() {
        return List.of(
                new NodeInput("start", "START", "Start Trigger", "Entry point", 1, 60, 120, List.of("ORG_ADMIN", "RECRUITER"), List.of(), List.of(), Map.of(), 24, 48, 2, false),
                new NodeInput("screening", "RECRUITER_SCREENING", "Recruiter Screening", "Initial review", 2, 260, 120, List.of("RECRUITER"), List.of(), List.of(), Map.of(), 48, 72, 2, false),
                new NodeInput("decision", "MANUAL_DECISION", "Manual Decision Gate", "Human hiring decision", 3, 460, 120, List.of("HIRING_MANAGER", "ORG_ADMIN"), List.of(), List.of(), Map.of(), 48, 96, 2, true),
                new NodeInput("end", "END", "Completed", "Workflow exit", 4, 660, 120, List.of("ORG_ADMIN", "RECRUITER"), List.of(), List.of(), Map.of(), 24, 48, 2, false)
        );
    }

    private List<ConnectionInput> defaultStarterConnections() {
        return List.of(
                new ConnectionInput("start", "screening", "Begin Screening", null, 1),
                new ConnectionInput("screening", "decision", "Submit Review", null, 2),
                new ConnectionInput("decision", "end", "Decision Finalized", null, 3)
        );
    }

    private String uniqueSlug(Long orgId, String name) {
        String base = governance.toSlug(name);
        if (workflowRepo.findByOrganizationIdAndSlug(orgId, base).isEmpty()) {
            return base;
        }
        return base + "-" + UUID.randomUUID().toString().substring(0, 6);
    }

    private String computeChecksum(List<WorkflowNode> nodes, List<WorkflowConnection> conns) {
        try {
            StringBuilder raw = new StringBuilder();
            for (WorkflowNode n : nodes) {
                raw.append(n.getNodeKey()).append(':').append(n.getNodeType()).append(':').append(n.getStageOrder()).append(';');
            }
            for (WorkflowConnection c : conns) {
                raw.append(c.getSourceNodeKey()).append("->").append(c.getTargetNodeKey()).append(';');
            }
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).substring(0, 24);
        } catch (Exception ex) {
            return UUID.randomUUID().toString().substring(0, 16);
        }
    }

    private String writeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException ex) {
            return "{}";
        }
    }
}
