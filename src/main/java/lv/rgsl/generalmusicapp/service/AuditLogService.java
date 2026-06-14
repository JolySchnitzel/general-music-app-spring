package lv.rgsl.generalmusicapp.service;

import lv.rgsl.generalmusicapp.model.AppUser;
import lv.rgsl.generalmusicapp.model.AuditLog;
import lv.rgsl.generalmusicapp.repository.AuditLogRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AuditLogService {
    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public void log(AppUser user, String action, String details) {
        AuditLog log = new AuditLog();
        log.setUser(user);
        log.setAction(action);
        log.setDetails(details);
        log.setCreatedAt(LocalDateTime.now());
        auditLogRepository.save(log);
    }

    public List<AuditLog> latestLogs() {
        return auditLogRepository.findTop100ByOrderByCreatedAtDesc();
    }
}
