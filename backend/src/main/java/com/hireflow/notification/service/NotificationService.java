package com.hireflow.notification.service;

import com.hireflow.auth.entity.User;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.notification.entity.Notification;
import com.hireflow.notification.repository.NotificationRepository;
import com.hireflow.user.service.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class NotificationService {

    public record NotificationDto(
            Long id,
            String title,
            String message,
            String type,
            boolean read,
            String referenceId,
            Instant createdAt
    ) {}

    private final NotificationRepository notificationRepository;
    private final UserService userService;

    public NotificationService(NotificationRepository notificationRepository, UserService userService) {
        this.notificationRepository = notificationRepository;
        this.userService = userService;
    }

    @Transactional
    public void createNotification(User user, String title, String message, String type, String referenceId) {
        Notification notification = new Notification();
        notification.setUser(user);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setType(type);
        notification.setReferenceId(referenceId);
        notificationRepository.save(notification);
    }

    @Transactional(readOnly = true)
    public List<NotificationDto> getUserNotifications(String email) {
        User user = userService.getAuthenticatedUser(email);
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(n -> new NotificationDto(n.getId(), n.getTitle(), n.getMessage(), n.getType(), n.isRead(), n.getReferenceId(), n.getCreatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(String email) {
        User user = userService.getAuthenticatedUser(email);
        return notificationRepository.countByUserIdAndReadFalse(user.getId());
    }

    @Transactional
    public NotificationDto markAsRead(String email, Long id) {
        User user = userService.getAuthenticatedUser(email);
        Notification n = notificationRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        n.setRead(true);
        n = notificationRepository.save(n);
        return new NotificationDto(n.getId(), n.getTitle(), n.getMessage(), n.getType(), n.isRead(), n.getReferenceId(), n.getCreatedAt());
    }
}
