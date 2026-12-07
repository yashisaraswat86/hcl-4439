
package com.smarthrms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record JobDescriptionRequest(

        @NotBlank
        @Size(max = 255)
        String title,

        @NotBlank
        @Size(max = 1000)
        String skills,

        @Size(max = 100)
        String experience,

        @Size(max = 255)
        String location,

        @Size(max = 255)
        String employmentType

) {}

