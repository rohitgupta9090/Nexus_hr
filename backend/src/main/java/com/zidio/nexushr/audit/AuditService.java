package com.zidio.nexushr.audit;

import com.zidio.nexushr.employee.Employee;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public void log(Employee actor, String action, String details) {
        AuditLog entry = new AuditLog();
        if (actor != null) {
            entry.setActorId(actor.getId());
            entry.setActorName(actor.getFullName());
        }
        entry.setAction(action);
        entry.setDetails(details);
        auditLogRepository.save(entry);
    }
}
