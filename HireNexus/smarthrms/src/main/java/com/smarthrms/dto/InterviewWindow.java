package com.smarthrms.dto;

import java.time.LocalDateTime;

// Internal query projection; never returned to the client.
public record InterviewWindow(Long id, Long interviewerId, Long candidateId,
                              LocalDateTime start, Integer durationMinutes) {}
