CREATE TABLE IF NOT EXISTS hn_availability (
 user_id BIGINT PRIMARY KEY, days VARCHAR(30) NOT NULL, start_time VARCHAR(5) NOT NULL,
 end_time VARCHAR(5) NOT NULL, break_start VARCHAR(5), break_end VARCHAR(5),
 buffer_minutes INT NOT NULL, skills VARCHAR(500) NOT NULL
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS hn_leave (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL, starts_at DATETIME NOT NULL,
 ends_at DATETIME NOT NULL, INDEX idx_hn_leave_user(user_id,starts_at)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS hn_booking_invite (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, application_id BIGINT NOT NULL, created_by VARCHAR(150) NOT NULL,
 duration_minutes INT NOT NULL, meeting_link VARCHAR(1000), expires_at DATETIME NOT NULL,
 state VARCHAR(20) NOT NULL, interview_id BIGINT, created_at DATETIME NOT NULL,
 INDEX idx_hn_inv_app(application_id,state)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS hn_booking_slot (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, invite_id BIGINT NOT NULL, interviewer_id BIGINT NOT NULL,
 starts_at DATETIME NOT NULL, INDEX idx_hn_slot_inv(invite_id)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS hn_reschedule_request (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, interview_id BIGINT NOT NULL,
 application_id BIGINT NOT NULL, reason VARCHAR(500) NOT NULL, state VARCHAR(20) NOT NULL,
 created_at DATETIME NOT NULL, INDEX idx_hn_req_app(application_id,state)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS hn_audit (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, application_id BIGINT NOT NULL,
 entity_type VARCHAR(30) NOT NULL, entity_id BIGINT NOT NULL, actor VARCHAR(150) NOT NULL,
 action_name VARCHAR(40) NOT NULL, from_state VARCHAR(40), to_state VARCHAR(40),
 created_at DATETIME NOT NULL, INDEX idx_hn_audit_app(application_id,created_at)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS hn_reminder_claim (
 claim_key VARCHAR(160) PRIMARY KEY, created_at DATETIME NOT NULL
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS hn_evidence_snapshot (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, application_id BIGINT NOT NULL, resume_hash VARCHAR(64) NOT NULL,
 job_hash VARCHAR(64) NOT NULL, analysis MEDIUMTEXT NOT NULL, resume_pdf LONGBLOB NOT NULL, created_at DATETIME NOT NULL,
 INDEX idx_hn_evidence_app(application_id,created_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS hn_review_note (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, application_id BIGINT NOT NULL, reviewer VARCHAR(150) NOT NULL,
 rubric_version VARCHAR(20) NOT NULL, criterion VARCHAR(40) NOT NULL, assessment VARCHAR(30) NOT NULL,
 notes VARCHAR(1000) NOT NULL, created_at DATETIME NOT NULL, INDEX idx_hn_review_app(application_id,id)
) ENGINE=InnoDB;
