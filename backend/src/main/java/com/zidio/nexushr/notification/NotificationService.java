package com.zidio.nexushr.notification;

import com.zidio.nexushr.employee.Employee;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Multi-channel notification hub: persists in-app notifications, pushes them
 * over WebSocket (STOMP) for real-time delivery, and sends email when SMTP
 * is configured (falls back to logging otherwise so demos need no mail server).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final SimpMessagingTemplate messagingTemplate;
    private final JavaMailSender mailSender;

    @Value("${spring.mail.host:}")
    private String mailHost;

    @Value("${app.mail.from}")
    private String mailFrom;

    public Notification notify(Employee recipient, String title, String message, String type) {
        Notification notification = new Notification();
        notification.setRecipient(recipient);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setType(type);
        notification = notificationRepository.save(notification);

        // Real-time push over WebSocket
        try {
            messagingTemplate.convertAndSend("/topic/notifications/" + recipient.getId(),
                    Map.of("id", notification.getId(), "title", title, "message", message, "type", type));
        } catch (Exception e) {
            log.warn("WebSocket push failed for employee {}: {}", recipient.getId(), e.getMessage());
        }

        sendEmail(recipient.getEmail(), title, message);
        return notification;
    }

    @Async
    protected void sendEmail(String to, String subject, String body) {
        if (mailHost == null || mailHost.isBlank()) {
            log.info("[EMAIL simulated] to={} subject={}", to, subject);
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(mailFrom);
            message.setTo(to);
            message.setSubject("[NexusHR] " + subject);
            message.setText(body);
            mailSender.send(message);
        } catch (Exception e) {
            log.error("Email send failed to {}: {}", to, e.getMessage());
        }
    }
}
