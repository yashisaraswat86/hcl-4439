package com.smarthrms.dto;
import com.smarthrms.enums.Role;
import jakarta.validation.constraints.*;
public record StaffRegistrationRequest(
        @NotBlank @Size(max=100) String name,
        @NotBlank @Email @Size(max=150) String email,
        @NotBlank @Size(min=8,max=72) String password,
        @NotNull Role role) {}
