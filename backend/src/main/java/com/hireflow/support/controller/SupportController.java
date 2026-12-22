package com.hireflow.support.controller;

import com.hireflow.common.dto.ApiResponse;
import com.hireflow.support.service.SupportService;
import com.hireflow.support.service.SupportService.*;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

@RestController
@RequestMapping("/api/v1/support")
public class SupportController {

    private final SupportService supportService;

    public SupportController(SupportService supportService) {
        this.supportService = supportService;
    }

    @GetMapping("/tickets")
    public ResponseEntity<ApiResponse<List<TicketDto>>> listTickets(
            Authentication auth,
            @RequestParam(required = false) Long organizationId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(
                ApiResponse.ok(supportService.listTickets(auth.getName(), organizationId, status, priority, search)));
    }

    @PostMapping("/tickets")
    public ResponseEntity<ApiResponse<TicketDto>> createTicket(
            Authentication auth,
            @Valid @RequestBody CreateTicketRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Support ticket created", supportService.createTicket(auth.getName(), request)));
    }

    @GetMapping("/tickets/{id}")
    public ResponseEntity<ApiResponse<TicketDto>> getTicket(Authentication auth, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(supportService.getTicket(auth.getName(), id)));
    }

    @PutMapping("/tickets/{id}")
    public ResponseEntity<ApiResponse<TicketDto>> updateTicket(
            Authentication auth,
            @PathVariable Long id,
            @RequestBody UpdateTicketRequest request) {
        return ResponseEntity
                .ok(ApiResponse.ok("Ticket updated", supportService.updateTicket(auth.getName(), id, request)));
    }

    @GetMapping("/tickets/{id}/messages")
    public ResponseEntity<ApiResponse<List<SupportMessageDto>>> listMessages(Authentication auth,
            @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(supportService.getMessages(auth.getName(), id)));
    }

    @PostMapping("/tickets/{id}/messages")
    public ResponseEntity<ApiResponse<SupportMessageDto>> addMessage(
            Authentication auth,
            @PathVariable Long id,
            @Valid @RequestBody CreateMessageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Message posted", supportService.addMessage(auth.getName(), id, request)));
    }

    @PostMapping("/tickets/{id}/attachments")
    public ResponseEntity<ApiResponse<SupportMessageDto>> uploadAttachment(
            Authentication auth,
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String note) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Attachment uploaded",
                        supportService.uploadAttachment(auth.getName(), id, file, note)));
    }

    @GetMapping("/tickets/{id}/attachments/{fileName}")
    public ResponseEntity<Resource> downloadAttachment(
            Authentication auth,
            @PathVariable Long id,
            @PathVariable String fileName) {
        Resource res = supportService.loadAttachment(auth.getName(), id, fileName);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(res);
    }
}
