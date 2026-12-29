package com.smarthrms.dto;

public record CandidateResponse(
        Long id,
        String name,
        String email,
        String phone,
        String skills,
        boolean resumeUploaded
) {
}
