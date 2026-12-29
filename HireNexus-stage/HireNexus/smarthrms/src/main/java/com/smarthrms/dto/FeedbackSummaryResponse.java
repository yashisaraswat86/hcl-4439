
package com.smarthrms.dto;

public record FeedbackSummaryResponse(

        Long interviewId,
        Integer feedbackCount,
        Double averageTechnicalRating,
        Double averageCommunicationRating,
        String summary

) {}

