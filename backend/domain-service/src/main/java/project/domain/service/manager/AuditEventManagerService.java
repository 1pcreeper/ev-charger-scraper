package project.domain.service.manager;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import project.domain.model.entity.AuditEvent;
import project.domain.repository.AuditEventRepository;
import project.domain.service.base.AbstractBaseService;

@Service
public class AuditEventManagerService extends AbstractBaseService<AuditEvent, Long> {

    @Autowired
    public AuditEventManagerService(AuditEventRepository auditEventRepository) {
        super(auditEventRepository, "AuditEvent");
    }
}
