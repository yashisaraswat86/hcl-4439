-- READ ONLY. Run against your local HireNexus database. Review IDs, do not auto-delete.
-- Find already-active overlapping bookings of the same interviewer or same applicant.
SELECT i.id AS interview_a, j.id AS interview_b,
       CASE WHEN i.interviewer_id = j.interviewer_id THEN 'INTERVIEWER'
            ELSE 'CANDIDATE' END AS conflict,
       i.scheduled_at AS a_start, j.scheduled_at AS b_start
FROM interviews i
JOIN applications a ON a.id = i.application_id
JOIN interviews j ON j.id > i.id
JOIN applications b ON b.id = j.application_id
WHERE i.status IN ('SCHEDULED','RESCHEDULED')
  AND j.status IN ('SCHEDULED','RESCHEDULED')
  AND i.duration_minutes > 0 AND j.duration_minutes > 0
  AND (i.interviewer_id = j.interviewer_id OR a.candidate_id = b.candidate_id)
  AND i.scheduled_at < DATE_ADD(j.scheduled_at, INTERVAL j.duration_minutes MINUTE)
  AND j.scheduled_at < DATE_ADD(i.scheduled_at, INTERVAL i.duration_minutes MINUTE);

-- Find active records that need manual review before scheduling.
SELECT i.id, i.interviewer_id, i.duration_minutes, a.status AS application_status
FROM interviews i JOIN applications a ON a.id = i.application_id
WHERE i.status IN ('SCHEDULED','RESCHEDULED')
  AND (i.duration_minutes IS NULL OR i.duration_minutes <= 0 OR i.interviewer_id IS NULL
       OR a.status IN ('REJECTED','WITHDRAWN','HIRED'));
