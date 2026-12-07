package com.smarthrms.dto;
import java.time.LocalDateTime;
public record RecruiterApplicationResponse(Long applicationId,
                                           Long jobId, String jobTitle,
                                           Long candidateId, String candidateName,
                                           String candidateEmail, String skills,
                                           boolean resumeUploaded, String status,
                                           LocalDateTime appliedAt) {}
