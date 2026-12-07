
package com.smarthrms.dto;

public record InterviewQuestionResponse(

        Long interviewId,
        String jobTitle,
        String difficulty,
        Integer questionCount,
        String questions

) {}

