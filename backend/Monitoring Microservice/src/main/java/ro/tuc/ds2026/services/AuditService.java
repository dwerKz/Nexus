package ro.tuc.ds2026.services;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ro.tuc.ds2026.entities.AuditEntry;
import ro.tuc.ds2026.repositories.AuditEntryRepository;

@Service
public class AuditService {
    private static final int MAX_PAGE_SIZE = 200;
    private static final String UNKNOWN_ACTOR = "unknown";

    private final AuditEntryRepository entries;

    public AuditService(AuditEntryRepository entries) {
        this.entries = entries;
    }

    @Transactional
    public void record(String actor, String action, String targetType, Object targetId, String details) {
        String who = actor == null || actor.isBlank() ? UNKNOWN_ACTOR : actor;
        String target = targetId == null ? null : targetId.toString();
        entries.save(new AuditEntry(who, action, targetType, target, details));
    }

    public List<AuditEntry> list(int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        return entries.findAll(PageRequest.of(Math.max(page, 0), safeSize, Sort.by(Sort.Direction.DESC, "createdAt")))
                .getContent();
    }
}
