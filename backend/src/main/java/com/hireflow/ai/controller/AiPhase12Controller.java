package com.hireflow.ai.controller;

import com.hireflow.ai.service.*;
import com.hireflow.common.dto.ApiResponse;
import com.hireflow.enterprise.entity.JobPosting;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/ai")
public class AiPhase12Controller {

    public record RawResumeRequest(Long organizationId, Long candidateUserId, String fileName, String rawText) {}
    public record ToggleWorkflowRequest(Long organizationId, boolean enabled) {}

    private final ResumeIntelligenceService resumeService;
    private final JobIntelligenceService jobService;
    private final CandidateMatchingService matchingService;
    private final SemanticSearchService searchService;
    private final InterviewPrepAndAnalysisService interviewAiService;
    private final CodingAiAssistantService codingAiService;
    private final WorkflowAutomationService workflowService;
    private final CopilotService copilotService;
    private final PredictiveAnalyticsService predictiveService;

    public AiPhase12Controller(
            ResumeIntelligenceService resumeService,
            JobIntelligenceService jobService,
            CandidateMatchingService matchingService,
            SemanticSearchService searchService,
            InterviewPrepAndAnalysisService interviewAiService,
            CodingAiAssistantService codingAiService,
            WorkflowAutomationService workflowService,
            CopilotService copilotService,
            PredictiveAnalyticsService predictiveService) {
        this.resumeService = resumeService;
        this.jobService = jobService;
        this.matchingService = matchingService;
        this.searchService = searchService;
        this.interviewAiService = interviewAiService;
        this.codingAiService = codingAiService;
        this.workflowService = workflowService;
        this.copilotService = copilotService;
        this.predictiveService = predictiveService;
    }

    // --- Module 2: Resume Parsing ---
    @PostMapping(value = "/resumes/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ResumeIntelligenceService.ResumeParseDto>> uploadResume(
            Authentication auth,
            @RequestParam(required = false) Long organizationId,
            @RequestParam(required = false) Long candidateUserId,
            @RequestPart("file") MultipartFile file) {
        return ResponseEntity.ok(ApiResponse.ok("Resume parsed successfully",
                resumeService.uploadAndParse(auth.getName(), organizationId, candidateUserId, file)));
    }

    @PostMapping("/resumes/parse-text")
    public ResponseEntity<ApiResponse<ResumeIntelligenceService.ResumeParseDto>> parseResumeText(
            Authentication auth, @RequestBody RawResumeRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Resume text parsed successfully",
                resumeService.parseRawText(auth.getName(), req.organizationId(), req.candidateUserId(), req.fileName(), req.rawText())));
    }

    @GetMapping("/resumes")
    public ResponseEntity<ApiResponse<List<ResumeIntelligenceService.ResumeParseDto>>> listResumes(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Parsed resumes loaded", resumeService.listResumes(auth.getName(), organizationId)));
    }

    @GetMapping("/resumes/{jobId}")
    public ResponseEntity<ApiResponse<ResumeIntelligenceService.ResumeParseDto>> getResume(
            Authentication auth, @PathVariable Long jobId, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Resume details loaded", resumeService.getResume(auth.getName(), jobId, organizationId)));
    }

    @PutMapping("/resumes/{jobId}/correction")
    public ResponseEntity<ApiResponse<ResumeIntelligenceService.ResumeParseDto>> correctResume(
            Authentication auth,
            @PathVariable Long jobId,
            @RequestParam(required = false) Long organizationId,
            @RequestBody ResumeIntelligenceService.CorrectionRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Resume extraction updated",
                resumeService.correctExtraction(auth.getName(), jobId, organizationId, req)));
    }

    // --- Module 3: JD Intelligence ---
    @PostMapping("/jobs/analyze")
    public ResponseEntity<ApiResponse<JobIntelligenceService.JdIntelligenceDto>> analyzeJd(
            Authentication auth, @RequestBody JobIntelligenceService.GenerateJdRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Job description analyzed", jobService.generateAndAnalyze(auth.getName(), req)));
    }

    @PostMapping("/jobs/approve")
    public ResponseEntity<ApiResponse<Map<String, Object>>> approveJd(
            Authentication auth, @RequestBody JobIntelligenceService.ApproveJdRequest req) {
        JobPosting job = jobService.approveAndSaveJob(auth.getName(), req);
        return ResponseEntity.ok(ApiResponse.ok("Job description approved and saved",
                Map.of("id", job.getId(), "title", job.getTitle(), "status", job.getStatus())));
    }

    // --- Module 4: Candidate-Job Matching ---
    @PostMapping("/matching/evaluate")
    public ResponseEntity<ApiResponse<CandidateMatchingService.MatchDto>> evaluateMatch(
            Authentication auth, @RequestBody CandidateMatchingService.EvaluateMatchRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Candidate match evaluated", matchingService.evaluateMatch(auth.getName(), req)));
    }

    @PostMapping("/matching/jobs/{jobId}/recalculate")
    public ResponseEntity<ApiResponse<List<CandidateMatchingService.MatchDto>>> recalculateMatches(
            Authentication auth, @PathVariable Long jobId, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Job matches recalculated",
                matchingService.recalculateJobMatches(auth.getName(), organizationId, jobId)));
    }

    @GetMapping("/matching")
    public ResponseEntity<ApiResponse<List<CandidateMatchingService.MatchDto>>> listMatches(
            Authentication auth,
            @RequestParam(required = false) Long organizationId,
            @RequestParam(required = false) Long jobId) {
        return ResponseEntity.ok(ApiResponse.ok("Candidate matches loaded",
                matchingService.listMatches(auth.getName(), organizationId, jobId)));
    }

    @PutMapping("/matching/{matchId}/review")
    public ResponseEntity<ApiResponse<CandidateMatchingService.MatchDto>> reviewMatch(
            Authentication auth, @PathVariable Long matchId, @RequestBody CandidateMatchingService.ReviewMatchRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Human review recorded", matchingService.reviewMatch(auth.getName(), matchId, req)));
    }

    // --- Module 5: Semantic Candidate Search ---
    @PostMapping("/candidates/search")
    public ResponseEntity<ApiResponse<SemanticSearchService.SearchResponse>> semanticSearch(
            Authentication auth, @RequestBody SemanticSearchService.SearchRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Semantic candidate search completed",
                searchService.searchCandidates(auth.getName(), req)));
    }

    @GetMapping("/candidates/search/history")
    public ResponseEntity<ApiResponse<List<SemanticSearchService.SearchHistoryDto>>> searchHistory(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Search history loaded", searchService.getHistory(auth.getName(), organizationId)));
    }

    // --- Modules 6 & 7: Interview Prep & Answer Analysis ---
    @PostMapping("/interviews/preparation")
    public ResponseEntity<ApiResponse<InterviewPrepAndAnalysisService.PrepDto>> generatePrep(
            Authentication auth, @RequestBody InterviewPrepAndAnalysisService.PrepRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Interview preparation generated", interviewAiService.generatePreparation(auth.getName(), req)));
    }

    @PutMapping("/interviews/preparation/{prepId}")
    public ResponseEntity<ApiResponse<InterviewPrepAndAnalysisService.PrepDto>> updatePrep(
            Authentication auth, @PathVariable Long prepId, @RequestBody InterviewPrepAndAnalysisService.UpdatePrepRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Interview preparation updated", interviewAiService.updatePreparation(auth.getName(), prepId, req)));
    }

    @GetMapping("/interviews/{interviewId}/preparation")
    public ResponseEntity<ApiResponse<InterviewPrepAndAnalysisService.PrepDto>> getPrep(
            Authentication auth, @PathVariable Long interviewId, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Interview preparation loaded", interviewAiService.getLatestPreparation(auth.getName(), interviewId, organizationId)));
    }

    @PostMapping("/interviews/analysis")
    public ResponseEntity<ApiResponse<InterviewPrepAndAnalysisService.AnalysisDto>> analyzeResponses(
            Authentication auth, @RequestBody InterviewPrepAndAnalysisService.AnalyzeRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Interview response analysis created", interviewAiService.analyzeResponses(auth.getName(), req)));
    }

    @GetMapping("/interviews/{interviewId}/analysis")
    public ResponseEntity<ApiResponse<List<InterviewPrepAndAnalysisService.AnalysisDto>>> listAnalyses(
            Authentication auth, @PathVariable Long interviewId, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Interview analyses loaded", interviewAiService.listAnalyses(auth.getName(), interviewId, organizationId)));
    }

    @PutMapping("/interviews/analysis/{analysisId}/review")
    public ResponseEntity<ApiResponse<InterviewPrepAndAnalysisService.AnalysisDto>> reviewAnalysis(
            Authentication auth, @PathVariable Long analysisId, @RequestBody InterviewPrepAndAnalysisService.ReviewAnalysisRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Interview analysis review saved", interviewAiService.reviewAnalysis(auth.getName(), analysisId, req)));
    }

    // --- Module 8: Coding AI Assistant ---
    @PostMapping("/coding/draft")
    public ResponseEntity<ApiResponse<CodingAiAssistantService.ChallengeDraftDto>> draftChallenge(
            Authentication auth, @RequestBody CodingAiAssistantService.DraftChallengeRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Coding challenge draft generated", codingAiService.generateChallengeDraft(auth.getName(), req)));
    }

    @PostMapping("/coding/assist")
    public ResponseEntity<ApiResponse<CodingAiAssistantService.CodingAssistDto>> assistOnCode(
            Authentication auth, @RequestBody CodingAiAssistantService.AssistCodeRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Coding AI analysis completed", codingAiService.assistOnCode(auth.getName(), req)));
    }

    @GetMapping("/coding/history")
    public ResponseEntity<ApiResponse<List<CodingAiAssistantService.CodingAssistDto>>> codingAiHistory(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Coding AI history loaded", codingAiService.myHistory(auth.getName(), organizationId)));
    }

    // --- Module 9: Workflow Automation ---
    @GetMapping("/workflows")
    public ResponseEntity<ApiResponse<List<WorkflowAutomationService.WorkflowDto>>> listWorkflows(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Workflow rules loaded", workflowService.listWorkflows(auth.getName(), organizationId)));
    }

    @PostMapping("/workflows")
    public ResponseEntity<ApiResponse<WorkflowAutomationService.WorkflowDto>> createWorkflow(
            Authentication auth, @RequestBody WorkflowAutomationService.CreateWorkflowRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Workflow automation created", workflowService.createWorkflow(auth.getName(), req)));
    }

    @PutMapping("/workflows/{workflowId}/toggle")
    public ResponseEntity<ApiResponse<WorkflowAutomationService.WorkflowDto>> toggleWorkflow(
            Authentication auth, @PathVariable Long workflowId, @RequestBody ToggleWorkflowRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Workflow automation updated",
                workflowService.toggleWorkflow(auth.getName(), workflowId, req.organizationId(), req.enabled())));
    }

    @PostMapping("/workflows/trigger")
    public ResponseEntity<ApiResponse<WorkflowAutomationService.ExecutionDto>> triggerWorkflow(
            Authentication auth, @RequestBody WorkflowAutomationService.TriggerWorkflowRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Workflow trigger processed", workflowService.trigger(auth.getName(), req)));
    }

    @PostMapping("/workflows/executions/{executionId}/approve")
    public ResponseEntity<ApiResponse<WorkflowAutomationService.ExecutionDto>> approveWorkflowExecution(
            Authentication auth, @PathVariable Long executionId, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Workflow execution approved",
                workflowService.approveExecution(auth.getName(), executionId, organizationId)));
    }

    @GetMapping("/workflows/executions")
    public ResponseEntity<ApiResponse<List<WorkflowAutomationService.ExecutionDto>>> listWorkflowExecutions(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Workflow executions loaded", workflowService.listExecutions(auth.getName(), organizationId)));
    }

    // --- Module 10: Multi-Tenant RAG Copilot ---
    @PostMapping("/copilot/knowledge")
    public ResponseEntity<ApiResponse<CopilotService.KnowledgeDocDto>> addKnowledgeDoc(
            Authentication auth, @RequestBody CopilotService.AddKnowledgeRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Knowledge document added", copilotService.addKnowledgeDoc(auth.getName(), req)));
    }

    @GetMapping("/copilot/knowledge")
    public ResponseEntity<ApiResponse<List<CopilotService.KnowledgeDocDto>>> listKnowledgeDocs(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Knowledge documents loaded", copilotService.listKnowledgeDocs(auth.getName(), organizationId)));
    }

    @PostMapping("/copilot/ask")
    public ResponseEntity<ApiResponse<CopilotService.CopilotReplyDto>> askCopilot(
            Authentication auth, @RequestBody CopilotService.AskCopilotRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Copilot response generated", copilotService.ask(auth.getName(), req)));
    }

    @PostMapping("/copilot/{conversationId}/confirm")
    public ResponseEntity<ApiResponse<CopilotService.CopilotReplyDto>> confirmCopilotAction(
            Authentication auth, @PathVariable Long conversationId, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Copilot action confirmed", copilotService.confirmAction(auth.getName(), conversationId, organizationId)));
    }

    @GetMapping("/copilot/history")
    public ResponseEntity<ApiResponse<List<CopilotService.CopilotReplyDto>>> copilotHistory(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Copilot history loaded", copilotService.history(auth.getName(), organizationId)));
    }

    // --- Module 11: Predictive Recruitment Analytics ---
    @GetMapping("/analytics/predictive")
    public ResponseEntity<ApiResponse<PredictiveAnalyticsService.PredictiveOverviewDto>> predictiveAnalytics(
            Authentication auth, @RequestParam(required = false) Long organizationId) {
        return ResponseEntity.ok(ApiResponse.ok("Predictive analytics loaded", predictiveService.getPredictiveInsights(auth.getName(), organizationId)));
    }
}
