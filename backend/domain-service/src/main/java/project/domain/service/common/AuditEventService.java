package project.domain.service.common;

import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import project.domain.filter.RequestLoggingFilter;
import project.domain.model.entity.AuditEvent;
import project.domain.model.entity.User;
import project.domain.service.manager.AuditEventManagerService;

import java.time.Clock;
import java.util.Map;

@Service
public class AuditEventService {
    private final AuditEventManagerService auditEventManagerService;
    private final Clock clock;

    @Autowired
    public AuditEventService(AuditEventManagerService auditEventManagerService, Clock clock) {
        this.auditEventManagerService = auditEventManagerService;
        this.clock = clock;
    }

    @Transactional
    public AuditEvent record(
            User actor,
            String action,
            String targetType,
            String targetId,
            Map<String, Object> details
    ) {
        return auditEventManagerService.save(AuditEvent.builder()
                .actor(actor)
                .action(action)
                .targetType(targetType)
                .targetId(targetId)
                .requestId(MDC.get(RequestLoggingFilter.REQUEST_ID_MDC_KEY))
                .details(details == null ? Map.of() : details)
                .createdAt(clock.instant())
                .build());
    }
}
