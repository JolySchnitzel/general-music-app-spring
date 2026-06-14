package lv.rgsl.generalmusicapp.service;

import lv.rgsl.generalmusicapp.model.AppUser;
import lv.rgsl.generalmusicapp.model.LinkedAccount;
import lv.rgsl.generalmusicapp.model.SourcePlatform;
import lv.rgsl.generalmusicapp.repository.LinkedAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class LinkedAccountService {
    private final LinkedAccountRepository linkedAccountRepository;
    private final AuditLogService auditLogService;
    private final Messages messages;

    public LinkedAccountService(LinkedAccountRepository linkedAccountRepository,
                                AuditLogService auditLogService,
                                Messages messages) {
        this.linkedAccountRepository = linkedAccountRepository;
        this.auditLogService = auditLogService;
        this.messages = messages;
    }

    public List<LinkedAccount> findForUser(AppUser user) {
        return linkedAccountRepository.findByUserOrderByLinkedAtDesc(user);
    }

    @Transactional
    public void unlink(AppUser user, Long id) {
        LinkedAccount account = linkedAccountRepository.findByIdAndUser(id, user)
                .orElseThrow(() -> new IllegalArgumentException(messages.get("error.account.notFound")));
        SourcePlatform service = account.getService();
        linkedAccountRepository.delete(account);
        auditLogService.log(user, "ACCOUNT_UNLINKED", "Unlinked account for " + service.name());
    }
}
