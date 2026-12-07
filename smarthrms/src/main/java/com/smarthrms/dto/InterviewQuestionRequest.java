
package com.smarthrms.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record InterviewQuestionRequest(

        @NotNull
        @Pattern(regexp = "EASY|MEDIUM|HARD")
        String difficulty,

        @NotNull
        @Min(3)
        @Max(10)
        Integer questionCount

) {}

