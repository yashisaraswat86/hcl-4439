package com.smarthrms.dto;

import java.time.LocalDateTime;

// Only time intervals are exposed, not another recruiter's applicant details.
public record InterviewBusySlot(LocalDateTime start, LocalDateTime end) {}
