package com.smarthrms.controller;

import com.smarthrms.dto.JobResponse;
import com.smarthrms.dto.JobRequest;
import jakarta.validation.Valid;
import com.smarthrms.entity.Job;
import com.smarthrms.service.JobService;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/jobs")
public class JobController {

    private final JobService jobService;

    public JobController(JobService jobService) {
        this.jobService = jobService;
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'RECRUITER')")
    @PostMapping
    public ResponseEntity<JobResponse> createJob(
            @Valid @RequestBody JobRequest request,
            @RequestParam Long recruiterId,
            Authentication authentication) {

        if (request.salaryMin() != null && request.salaryMax() != null && request.salaryMin().compareTo(request.salaryMax()) > 0) {
            throw new IllegalArgumentException("Minimum salary cannot exceed maximum salary");
        }
        Job job = new Job();
        job.setTitle(request.title());
        job.setDescription(request.description());
        job.setLocation(request.location());
        job.setEmploymentType(request.employmentType());
        job.setSalaryMin(request.salaryMin());
        job.setSalaryMax(request.salaryMax());
        JobResponse createdJob = jobService.createJob(
                job,
                recruiterId,
                authentication.getName(),
                isAdmin(authentication)
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(createdJob);
    }

    @PreAuthorize("permitAll()")
    @GetMapping("/{id}")
    public ResponseEntity<JobResponse> getJobById(
            @PathVariable Long id,
            Authentication authentication) {

        String email = authentication != null
                ? authentication.getName()
                : null;

        try {
            return ResponseEntity.ok(
                    jobService.getJobById(
                            id, email, isAdmin(authentication)
                    )
            );
        } catch (EntityNotFoundException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'RECRUITER')")
    @GetMapping
    public ResponseEntity<List<JobResponse>> getAllJobs(
            Authentication authentication) {

        return ResponseEntity.ok(
                jobService.getAllJobs(
                        authentication.getName(),
                        isAdmin(authentication)
                )
        );
    }

    @PreAuthorize("permitAll()")
    @GetMapping("/published")
    public ResponseEntity<List<JobResponse>> getPublishedJobs() {

        return ResponseEntity.ok(
                jobService.getPublishedJobs()
        );
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'RECRUITER')")
    @PatchMapping("/{id}/publish")
    public ResponseEntity<JobResponse> publishJob(
            @PathVariable Long id,
            Authentication authentication) {

        try {
            return ResponseEntity.ok(
                    jobService.publishJob(
                            id,
                            authentication.getName(),
                            isAdmin(authentication)
                    )
            );
        } catch (EntityNotFoundException e) {
            return ResponseEntity.notFound().build();
        }
    }

    private boolean isAdmin(Authentication authentication) {

        return authentication != null &&
                authentication.getAuthorities()
                        .stream()
                        .anyMatch(authority ->
                                authority.getAuthority()
                                        .equals("ROLE_ADMIN"));
    }
}