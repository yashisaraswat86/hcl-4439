package com.smarthrms.controller;

import com.smarthrms.dto.InterviewRequest;
import com.smarthrms.dto.InterviewBusySlot;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;
import com.smarthrms.dto.InterviewResponse;
import com.smarthrms.dto.UpdateInterviewStatusRequest;
import com.smarthrms.entity.Interview;
import com.smarthrms.service.InterviewService;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/interviews")
public class InterviewController {

    private final InterviewService interviewService;

    public InterviewController(
            InterviewService interviewService) {

        this.interviewService = interviewService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'RECRUITER')")
    public ResponseEntity<InterviewResponse> scheduleInterview(
            @RequestParam Long applicationId,
            @Valid @RequestBody InterviewRequest request,
            Authentication authentication) {

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(a ->
                        a.getAuthority().equals("ROLE_ADMIN"));

        Interview interview = interviewService.scheduleInterview(
                applicationId,
                request.scheduledAt(),
                request.durationMinutes(),
                request.meetingLink(),
                request.interviewerId(),
                authentication.getName(),
                isAdmin
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(convertToResponse(interview));
    }

    @GetMapping("/application/{applicationId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECRUITER', 'CANDIDATE')")
    public ResponseEntity<List<InterviewResponse>> getInterviews(
            @PathVariable Long applicationId,
            Authentication authentication) {

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(a ->
                        a.getAuthority().equals("ROLE_ADMIN"));

        boolean isRecruiter = authentication.getAuthorities()
                .stream()
                .anyMatch(a ->
                        a.getAuthority().equals("ROLE_RECRUITER"));

        List<InterviewResponse> interviews =
                interviewService.getInterviewsByApplication(
                                applicationId,
                                authentication.getName(),
                                isAdmin,
                                isRecruiter
                        ).stream()
                        .map(this::convertToResponse)
                        .toList();

        return ResponseEntity.ok(interviews);
    }

    @PatchMapping("/{interviewId}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECRUITER')")
    public ResponseEntity<InterviewResponse> updateInterviewStatus(
            @PathVariable Long interviewId,
            @Valid @RequestBody UpdateInterviewStatusRequest request,
            Authentication authentication) {

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(a ->
                        a.getAuthority().equals("ROLE_ADMIN"));

        Interview interview = interviewService.updateInterviewStatus(
                interviewId,
                request.status(),
                authentication.getName(),
                isAdmin
        );

        return ResponseEntity.ok(
                convertToResponse(interview));
    }

    private InterviewResponse convertToResponse(
            Interview interview) {

        return new InterviewResponse(
                interview.getId(),
                interview.getApplication().getId(),
                interview.getScheduledAt(),
                interview.getDurationMinutes(),
                interview.getMeetingLink(),
                interview.getStatus().name(),
                interview.getInterviewer() != null
                        ? interview.getInterviewer().getId()
                        : null
        );
    }


    @GetMapping("/me")
    @PreAuthorize("hasRole('INTERVIEWER')")
    public List<InterviewResponse> getAssigned(Authentication authentication) {
        return interviewService.getAssignedInterviews(authentication.getName()).stream().map(this::convertToResponse).toList();
    }

    @PatchMapping("/{interviewId}/interviewer")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECRUITER')")
    public InterviewResponse assign(@PathVariable Long interviewId, @RequestParam Long interviewerId, Authentication authentication) {
        return convertToResponse(interviewService.assignInterviewer(interviewId, interviewerId, authentication.getName(), admin(authentication)));
    }

    public record RescheduleRequest(@jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Future java.time.LocalDateTime scheduledAt) {}

    @PatchMapping("/{interviewId}/reschedule")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECRUITER')")
    public InterviewResponse reschedule(@PathVariable Long interviewId, @Valid @RequestBody RescheduleRequest request, Authentication authentication) {
        return convertToResponse(interviewService.reschedule(interviewId, request.scheduledAt(), authentication.getName(), admin(authentication)));
    }

    @GetMapping("/availability")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECRUITER')")
    public List<InterviewBusySlot> availability(
            @RequestParam Long interviewerId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return interviewService.getInterviewerAvailability(interviewerId, date);
    }

    private boolean admin(Authentication authentication) {
        return authentication.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }
}
