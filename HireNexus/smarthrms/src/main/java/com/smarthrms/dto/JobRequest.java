package com.smarthrms.dto;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
public record JobRequest(@NotBlank @Size(max=255) String title,
                         @NotBlank @Size(max=2000) String description,
                         @Size(max=255) String location, @Size(max=255) String employmentType,
                         @PositiveOrZero BigDecimal salaryMin, @PositiveOrZero BigDecimal salaryMax) {}

