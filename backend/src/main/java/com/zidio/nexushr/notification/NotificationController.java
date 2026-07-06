package com.zidio.nexushr.notification;

import com.zidio.nexushr.employee.Employee;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationRepository notificationRepository;

    @GetMapping
    public List<Map<String, Object>> list(@AuthenticationPrincipal Employee me,
                                          @RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "20") int size) {
        return notificationRepository
                .findByRecipientIdOrderByCreatedAtDesc(me.getId(), PageRequest.of(page, Math.min(size, 50)))
                .stream().map(n -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("id", n.getId());
                    m.put("title", n.getTitle());
                    m.put("message", n.getMessage());
                    m.put("type", n.getType());
                    m.put("read", n.isRead());
                    m.put("createdAt", n.getCreatedAt());
                    return m;
                }).toList();
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount(@AuthenticationPrincipal Employee me) {
        return Map.of("count", notificationRepository.countByRecipientIdAndReadFalse(me.getId()));
    }

    @PostMapping("/mark-all-read")
    @Transactional
    public Map<String, String> markAllRead(@AuthenticationPrincipal Employee me) {
        notificationRepository.markAllRead(me.getId());
        return Map.of("message", "All notifications marked as read");
    }
}
