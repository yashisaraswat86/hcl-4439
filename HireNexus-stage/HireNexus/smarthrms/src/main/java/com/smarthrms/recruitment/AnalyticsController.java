package com.smarthrms.recruitment;

import java.util.*;
import java.time.LocalDateTime;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;

@RestController
@RequestMapping("/api/recruitment/analytics")
public class AnalyticsController {
    private final RecruitmentStore store;
    public AnalyticsController(RecruitmentStore store){this.store=store;}
    @GetMapping @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')") @Transactional(readOnly=true)
    public Map<String,Object> analytics(Authentication a,@RequestParam(required=false) Long jobId) {
        boolean admin=a.getAuthorities().stream().anyMatch(x->x.getAuthority().equals("ROLE_ADMIN"));
        String scope=" WHERE (? IS NULL OR j.id=?) AND (? OR j.recruiter_id=(SELECT id FROM users WHERE email=?)) ";
        Object[] args={jobId,jobId,admin,a.getName()};
        var j=store.jdbc(); var result=new LinkedHashMap<String,Object>();
        result.put("statusCounts",j.queryForList("SELECT a.status,COUNT(*) AS count FROM applications a JOIN jobs j ON j.id=a.job_id "+scope+" GROUP BY a.status",args));
        result.put("historicalStages",j.queryForList("SELECT h.to_state AS stage,COUNT(DISTINCT h.application_id) AS count FROM hn_audit h JOIN applications a ON a.id=h.application_id JOIN jobs j ON j.id=a.job_id "+scope+" AND h.entity_type='APPLICATION' AND h.to_state IS NOT NULL GROUP BY h.to_state",args));
        result.put("offerCounts",j.queryForList("SELECT o.status,COUNT(*) AS count FROM offers o JOIN applications a ON a.id=o.application_id JOIN jobs j ON j.id=a.job_id "+scope+" GROUP BY o.status",args));
        result.put("avgDaysToHire",j.queryForObject("SELECT AVG(TIMESTAMPDIFF(SECOND,a.applied_at,h.created_at)/86400.0) FROM hn_audit h JOIN applications a ON a.id=h.application_id JOIN jobs j ON j.id=a.job_id "+scope+" AND h.entity_type='APPLICATION' AND h.to_state='HIRED'",Double.class,args));
        result.put("workload",j.queryForList("SELECT u.name AS interviewer,COUNT(i.id) AS interviews,SUM(i.duration_minutes) AS minutes FROM interviews i JOIN applications a ON a.id=i.application_id JOIN jobs j ON j.id=a.job_id JOIN users u ON u.id=i.interviewer_id "+scope+" AND i.status IN ('SCHEDULED','RESCHEDULED') AND i.scheduled_at >= CURRENT_TIMESTAMP GROUP BY u.id,u.name ORDER BY minutes DESC",args));
        result.put("stageDwell",j.queryForList("""
            SELECT h.to_state AS stage, AVG(TIMESTAMPDIFF(SECOND,h.created_at,(SELECT MIN(n.created_at) FROM hn_audit n WHERE n.application_id=h.application_id AND n.entity_type='APPLICATION' AND n.id>h.id))/3600.0) AS avg_hours
            FROM hn_audit h JOIN applications a ON a.id=h.application_id JOIN jobs j ON j.id=a.job_id
            """+scope+" AND h.entity_type='APPLICATION' AND h.to_state IS NOT NULL GROUP BY h.to_state",args));
        result.put("historyFrom",j.queryForObject("SELECT MIN(h.created_at) FROM hn_audit h JOIN applications a ON a.id=h.application_id JOIN jobs j ON j.id=a.job_id "+scope,LocalDateTime.class,args));
        return result;
    }
}
