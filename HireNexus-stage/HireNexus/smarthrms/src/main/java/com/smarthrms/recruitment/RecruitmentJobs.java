package com.smarthrms.recruitment;

import com.smarthrms.enums.*;
import com.smarthrms.notification.NotificationEvents;
import com.smarthrms.notification.NotificationEvent.Type;
import com.smarthrms.repository.*;
import java.time.*;
import org.springframework.scheduling.annotation.*;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;

@Configuration
@EnableScheduling
class RecruitmentScheduleConfig {}

@Component
public class RecruitmentJobs {
    private final RecruitmentStore store;
    private final ApplicationRepository apps;
    private final InterviewRepository interviews;
    private final OfferRepository offers;
    private final NotificationEvents notifications;
    private final TransactionTemplate tx;
    private final boolean enabled, notificationsEnabled;
    public RecruitmentJobs(RecruitmentStore store, ApplicationRepository apps, InterviewRepository interviews, OfferRepository offers,
                           NotificationEvents notifications, PlatformTransactionManager tm,
                           @Value("${RECRUITMENT_JOBS_ENABLED:false}") boolean enabled,
                           @Value("${app.notifications.enabled:false}") boolean notificationsEnabled) {
        this.store=store;this.apps=apps;this.interviews=interviews;this.offers=offers;this.notifications=notifications;
        this.tx=new TransactionTemplate(tm);tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        this.enabled=enabled;this.notificationsEnabled=notificationsEnabled;
    }
    private boolean claim(String key) {
        // Parent application/interview/offer row is locked before claim.
        if(store.jdbc().queryForObject("SELECT COUNT(*) FROM hn_reminder_claim WHERE claim_key=?",Long.class,key)>0) return false;
        store.jdbc().update("INSERT INTO hn_reminder_claim(claim_key,created_at) VALUES(?,?)",key,LocalDateTime.now());
        return true;
    }
    @Scheduled(fixedDelayString="${RECRUITMENT_JOB_POLL_MS:60000}",initialDelay=15000)
    public void poll() {
        if(!enabled) return;
        var j=store.jdbc(); var now=LocalDateTime.now();
        if(notificationsEnabled) for(Long id:j.queryForList("SELECT id FROM interviews WHERE status IN ('SCHEDULED','RESCHEDULED') AND scheduled_at>? AND scheduled_at<=? AND NOT EXISTS (SELECT 1 FROM hn_reminder_claim r WHERE r.claim_key=CONCAT('INTERVIEW:',interviews.id,':',COALESCE(schedule_revision,0),':',IF(scheduled_at<=?,'1H','24H'))) ORDER BY scheduled_at LIMIT 500",Long.class,now,now.plusHours(24),now.plusHours(1))) {
            safe(()->{
                Long appId=interviews.findApplicationId(id).orElse(null); if(appId==null)return;
                apps.findForUpdate(appId).orElseThrow();
                var i=interviews.findForUpdate(id).orElseThrow();
                var t=LocalDateTime.now();
                if(!RecruitmentStore.ACTIVE.contains(i.getStatus())||!i.getScheduledAt().isAfter(t)||i.getScheduledAt().isAfter(t.plusHours(24)))return;
                String key="INTERVIEW:"+id+":"+i.getScheduleRevision()+":";
                boolean dueSoon=!i.getScheduledAt().isAfter(t.plusHours(1));
                if(dueSoon) { claim(key+"24H"); if(claim(key+"1H")) notifications.reminder(i); }
                else if(claim(key+"24H")) notifications.reminder(i);
            });
        }
        for(Long id:j.queryForList("SELECT id FROM offers WHERE status='OFFERED' AND valid_until<=? AND (valid_until<? OR NOT EXISTS (SELECT 1 FROM hn_reminder_claim r WHERE r.claim_key=CONCAT('OFFER:',offers.id,':EXPIRING'))) ORDER BY valid_until LIMIT 500",Long.class,LocalDate.now().plusDays(1),LocalDate.now())) {
            safe(()->{
                Long appId=offers.findApplicationId(id).orElse(null);if(appId==null)return;
                apps.findForUpdate(appId).orElseThrow();
                var o=offers.findForUpdate(id).orElseThrow();
                if(o.getStatus()!=OfferStatus.OFFERED)return;
                if(LocalDate.now().isAfter(o.getValidUntil())) {
                    o.setStatus(OfferStatus.EXPIRED);offers.save(o);
                    store.audit(appId,"OFFER",id,"SYSTEM","AUTO_EXPIRED","OFFERED","EXPIRED");
                    notifications.candidate(Type.OFFER_EXPIRED,o.getApplication());
                } else if(notificationsEnabled && !o.getValidUntil().isAfter(LocalDate.now().plusDays(1)) && claim("OFFER:"+id+":EXPIRING")) notifications.candidate(Type.OFFER_EXPIRING,o.getApplication());
            });
        }
        j.update("DELETE FROM hn_evidence_snapshot WHERE created_at < ?",now.minusDays(30));
        j.update("UPDATE hn_booking_invite SET state='EXPIRED' WHERE state='OPEN' AND expires_at<=?",now);
    }
    private void safe(Runnable work) {
        try { tx.executeWithoutResult(s->work.run()); }
        catch(RuntimeException ex) { LoggerFactory.getLogger(RecruitmentJobs.class).warn("Recruitment job deferred: {}",ex.getClass().getSimpleName()); }
    }
}
