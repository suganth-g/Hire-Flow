package com.hireflow.notification.controller;

import com.hireflow.common.dto.ApiResponse;
import com.hireflow.notification.service.NotificationService;
import com.hireflow.notification.service.NotificationService.NotificationDto;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<NotificationDto>>> list(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(notificationService.getUserNotifications(auth.getName())));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<ApiResponse<Map<String, Long>>> unreadCount(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(Map.of("count", notificationService.getUnreadCount(auth.getName()))));
    }

    @PutMapping("/{id}/read")
    public ResponseEntity<ApiResponse<NotificationDto>> markRead(Authentication auth, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Notification marked as read", notificationService.markAsRead(auth.getName(), id)));
    }
}
