package com.smarthrms.dto;

import jakarta.validation.constraints.Size;

public record CandidateProfileUpdateRequest(
        @Size(max = 20) String phone,
        @Size(max = 2000) String skills
) {}

