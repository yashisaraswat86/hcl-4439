
package com.smarthrms.controller;

import com.smarthrms.dto.JobDescriptionRequest;
import com.smarthrms.dto.JobDescriptionResponse;
import com.smarthrms.dto.ResumeAnalysisResponse;
import com.smarthrms.dto.InterviewQuestionRequest;
import com.smarthrms.dto.InterviewQuestionResponse;
import com.smarthrms.dto.FeedbackSummaryResponse;

import com.smarthrms.service.AiJobService;
import com.smarthrms.service.AiResumeService;
import com.smarthrms.service.AiInterviewService;
import com.smarthrms.service.AiFeedbackService;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiJobService aiJobService;
    private final AiResumeService aiResumeService;
    private final AiInterviewService aiInterviewService;
    private final AiFeedbackService aiFeedbackService;

    public AiController(
            AiJobService aiJobService,
            AiResumeService aiResumeService,
            AiInterviewService aiInterviewService,
            AiFeedbackService aiFeedbackService) {

        this.aiJobService = aiJobService;
        this.aiResumeService = aiResumeService;
        this.aiInterviewService = aiInterviewService;
        this.aiFeedbackService = aiFeedbackService;
    }

    @PostMapping("/job-description")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECRUITER')")
    public JobDescriptionResponse generateJobDescription(
            @Valid @RequestBody JobDescriptionRequest request) {

        return aiJobService.generateJobDescription(request);
    }

    @PostMapping("/resume-analysis/{applicationId}")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResumeAnalysisResponse analyzeResume(
            @PathVariable Long applicationId,
            Authentication authentication) {

        return aiResumeService.analyzeResume(
                applicationId,
                authentication.getName()
        );
    }

    @PostMapping("/interview-questions/{interviewId}")
    @PreAuthorize("hasRole('INTERVIEWER')")
    public InterviewQuestionResponse generateQuestions(
            @PathVariable Long interviewId,
            @Valid @RequestBody InterviewQuestionRequest request,
            Authentication authentication) {

        return aiInterviewService.generateQuestions(
                interviewId,
                authentication.getName(),
                request
        );
    }

    @PostMapping("/feedback-summary/{interviewId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECRUITER')")
    public FeedbackSummaryResponse summarizeFeedback(
            @PathVariable Long interviewId,
            Authentication authentication) {

        return aiFeedbackService.summarizeFeedback(
                interviewId,
                authentication.getName()
        );
    }
}
