package com.arogya.rural.voice;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.data.domain.PageRequest;
import java.time.*;

/** Retain structured counts/audit evidence, remove terminal contact snapshots and rendered turns. */
@Service @RequiredArgsConstructor
public class VoiceRetentionService {
    private final CallAttemptRepository attempts;
    private final VoiceTurnRepository turns;
    private final VoiceSettings settings;
    private final Clock clock;
    private final VoiceProposalRepository proposals;
    private final VoiceConversationRepository conversations;
    private final VoiceAuditRepository audit;
    private final SelfServiceCallRepository selfService;
    @Transactional @Scheduled(fixedDelay=86400000,initialDelay=86400000)
    public void redact() {
        Instant cutoff=clock.instant().minus(Duration.ofDays(Math.max(1,settings.getSensitiveMetadataRetentionDays())));
        for(var a:attempts.findAll((r,q,b)->b.and(b.lessThan(r.get("endedAt"),cutoff),b.isNotNull(r.get("phone"))),PageRequest.of(0,500))) {
            a.setPhone(null);a.setErrorCode(null);turns.deleteByAttemptId(a.getId());
        }
        Instant sessionCutoff=clock.instant().minus(Duration.ofDays(settings.getSessionRetentionDays()));
        for(var session:selfService.findByExpiresAtBefore(clock.instant())) {
            session.setCodeHash(null);session.setOptionIds("");session.setSlotFingerprint(null);
            if(session.getExpiresAt().isBefore(sessionCutoff))selfService.delete(session);
        }
        var expired=conversations.findByExpiresAtBeforeOrderByExpiresAtAsc(sessionCutoff,PageRequest.of(0,500)).stream().map(VoiceConversation::getId).toList();
        if(!expired.isEmpty()) {proposals.deleteForConversations(expired);conversations.deleteAllByIdInBatch(expired);}
        var oldAudit=audit.findByCreatedAtBeforeOrderByCreatedAtAsc(clock.instant().minus(Duration.ofDays(settings.getAuditRetentionDays())),PageRequest.of(0,500)).stream().map(VoiceAudit::getId).toList();
        if(!oldAudit.isEmpty()) audit.deleteAllByIdInBatch(oldAudit);
    }
}
