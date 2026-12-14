package com.hireflow.realtime.controller;

import com.hireflow.common.dto.ApiResponse;
import com.hireflow.realtime.service.RealtimeInterviewService;
import com.hireflow.realtime.service.RealtimeInterviewService.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/interviews")
public class RealtimeInterviewController {

    private final RealtimeInterviewService realtimeService;

    public RealtimeInterviewController(RealtimeInterviewService realtimeService) {
        this.realtimeService = realtimeService;
    }

    @PostMapping("/{id}/rooms")
    public ResponseEntity<ApiResponse<RoomDto>> createRoom(
            @PathVariable Long id,
            @RequestParam(required = false, defaultValue = "TECHNICAL") String type) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Room ready", realtimeService.createOrGetRoom(id, type)));
    }

    @PostMapping("/rooms/{roomId}/join")
    public ResponseEntity<ApiResponse<RoomDto>> joinRoom(Authentication auth, @PathVariable String roomId) {
        return ResponseEntity.ok(ApiResponse.ok("Joined room", realtimeService.joinRoom(auth.getName(), roomId)));
    }

    @PostMapping("/rooms/{roomId}/leave")
    public ResponseEntity<ApiResponse<Void>> leaveRoom(Authentication auth, @PathVariable String roomId) {
        realtimeService.leaveRoom(auth.getName(), roomId);
        return ResponseEntity.ok(ApiResponse.ok("Left room", null));
    }

    @GetMapping("/rooms/{roomId}/token")
    public ResponseEntity<ApiResponse<RoomTokenDto>> getToken(Authentication auth, @PathVariable String roomId) {
        return ResponseEntity.ok(ApiResponse.ok(realtimeService.getRoomToken(auth.getName(), roomId)));
    }

    @GetMapping("/{id}/messages")
    public ResponseEntity<ApiResponse<List<ChatMessageDto>>> getMessages(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(realtimeService.getMessages(id)));
    }

    @PostMapping("/{id}/messages")
    public ResponseEntity<ApiResponse<ChatMessageDto>> sendMessage(
            Authentication auth,
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Message sent", realtimeService.sendMessage(auth.getName(), id, body.get("content"), body.get("messageType"))));
    }

    @PostMapping("/{id}/recordings/consent")
    public ResponseEntity<ApiResponse<Void>> consent(
            Authentication auth,
            @PathVariable Long id,
            @RequestBody Map<String, Boolean> body) {
        realtimeService.setRecordingConsent(auth.getName(), id, Boolean.TRUE.equals(body.get("consented")));
        return ResponseEntity.ok(ApiResponse.ok("Recording consent updated", null));
    }

    @PostMapping("/{id}/recordings")
    public ResponseEntity<ApiResponse<RecordingDto>> startRecording(Authentication auth, @PathVariable Long id) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Recording started", realtimeService.startRecording(auth.getName(), id)));
    }

    @PreAuthorize("hasAnyRole('ADMIN','INTERVIEWER','RECRUITER')")
    @GetMapping("/{id}/scorecards")
    public ResponseEntity<ApiResponse<List<ScorecardDto>>> getScorecards(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(realtimeService.getScorecards(id)));
    }

    @PreAuthorize("hasAnyRole('ADMIN','INTERVIEWER','RECRUITER')")
    @PostMapping("/{id}/scorecards")
    public ResponseEntity<ApiResponse<ScorecardDto>> submitScorecard(
            Authentication auth,
            @PathVariable Long id,
            @RequestBody ScorecardRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Scorecard submitted", realtimeService.submitScorecard(auth.getName(), id, req)));
    }
}
