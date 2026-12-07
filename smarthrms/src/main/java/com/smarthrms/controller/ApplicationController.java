package com.smarthrms.controller;

import com.smarthrms.dto.ApplicationResponse;
import com.smarthrms.dto.UpdateApplicationStatusRequest;
import com.smarthrms.dto.RecruiterApplicationResponse;
import com.smarthrms.service.ApplicationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import java.util.List;

@RestController
@RequestMapping("/api/applications")
public class ApplicationController {

    private final ApplicationService applicationService;

    public ApplicationController(ApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @PostMapping
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<ApplicationResponse> applyToJob(
            Authentication authentication,
            @RequestParam Long jobId) {

        ApplicationResponse application =
                applicationService.applyToJob(authentication.getName(), jobId);

        return ResponseEntity.status(HttpStatus.CREATED).body(application);
    }

    @GetMapping
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<List<ApplicationResponse>> getCandidateApplications(
            Authentication authentication) {

        return ResponseEntity.ok(
                applicationService.getCandidateApplications(authentication.getName())
        );
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECRUITER')")
    public ResponseEntity<ApplicationResponse> updateApplicationStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateApplicationStatusRequest request,
            Authentication authentication) {

        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_ADMIN"));

        return ResponseEntity.ok(
                applicationService.updateApplicationStatus(
                        id,
                        request.status(),
                        authentication.getName(),
                        isAdmin
                )
        );
    }

    @GetMapping("/{id}/resume")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<Resource> downloadCandidateResume(
            @PathVariable Long id,
            Authentication authentication) {

        String email = authentication.getName();

        Resource resource =
                applicationService.downloadCandidateResume(id, email);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"candidate-resume.pdf\""
                )
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(resource);
    }
    @GetMapping("/job/{jobId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECRUITER')")
    public ResponseEntity<List<RecruiterApplicationResponse>> getJobApplications(
            @PathVariable Long jobId, Authentication authentication) {
        return ResponseEntity.ok(applicationService.getJobApplications(jobId,
                authentication.getName(), hasRole(authentication, "ROLE_ADMIN")));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECRUITER', 'CANDIDATE')")
    public ResponseEntity<ApplicationResponse> getApplication(
            @PathVariable Long id, Authentication authentication) {
        return ResponseEntity.ok(applicationService.getApplication(id,
                authentication.getName(), hasRole(authentication, "ROLE_ADMIN"),
                hasRole(authentication, "ROLE_RECRUITER")));
    }

    private boolean hasRole(Authentication authentication, String role) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals(role));
    }
}
