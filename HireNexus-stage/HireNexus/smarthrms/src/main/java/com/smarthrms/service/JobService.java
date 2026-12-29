package com.smarthrms.service;

import com.smarthrms.dto.JobResponse;
import com.smarthrms.dto.RecruiterSummaryResponse;
import com.smarthrms.entity.Job;
import com.smarthrms.entity.User;
import com.smarthrms.enums.Role;
import com.smarthrms.repository.JobRepository;
import com.smarthrms.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Service
public class JobService {

    private final JobRepository jobRepository;
    private final UserRepository userRepository;

    public JobService(JobRepository jobRepository,
                      UserRepository userRepository) {
        this.jobRepository = jobRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public JobResponse createJob(
            Job job, Long recruiterId,
            String email, boolean isAdmin) {

        User recruiter = userRepository.findById(recruiterId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Recruiter not found"));

        if (recruiter.getRole() != Role.RECRUITER) {
            throw new IllegalArgumentException(
                    "The user is not a recruiter");
        }

        if (!isAdmin &&
                !Objects.equals(recruiter.getEmail(), email)) {

            throw new AccessDeniedException(
                    "You cannot create jobs for another recruiter");
        }

        job.setRecruiter(recruiter);
        job.setStatus("DRAFT");

        Job savedJob = jobRepository.save(job);

        return mapToResponse(savedJob);
    }

    @Transactional(readOnly = true)
    public JobResponse getJobById(
            Long id, String email, boolean isAdmin) {

        Job job = jobRepository.findById(id)
                .orElseThrow(() ->
                        new EntityNotFoundException("Job not found"));

        if (!"PUBLISHED".equals(job.getStatus())
                && !isAdmin
                && !Objects.equals(
                job.getRecruiter().getEmail(), email)) {

            throw new EntityNotFoundException("Job not found");
        }

        return mapToResponse(job);
    }

    @Transactional(readOnly = true)
    public List<JobResponse> getAllJobs(
            String email, boolean isAdmin) {

        List<Job> jobs;

        if (isAdmin) {
            jobs = jobRepository.findAll();
        } else {
            jobs = jobRepository.findByRecruiter_Email(email);
        }

        return jobs.stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<JobResponse> getPublishedJobs() {

        return jobRepository.findByStatus("PUBLISHED")
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional
    public JobResponse publishJob(
            Long id, String email, boolean isAdmin) {

        Job job = jobRepository.findById(id)
                .orElseThrow(() ->
                        new EntityNotFoundException("Job not found"));

        if (!isAdmin &&
                !Objects.equals(
                        job.getRecruiter().getEmail(), email)) {

            throw new AccessDeniedException(
                    "You cannot publish another recruiter's job");
        }

        job.setStatus("PUBLISHED");

        Job updatedJob = jobRepository.save(job);

        return mapToResponse(updatedJob);
    }

    private JobResponse mapToResponse(Job job) {

        User recruiter = job.getRecruiter();

        RecruiterSummaryResponse recruiterResponse =
                new RecruiterSummaryResponse(
                        recruiter.getId(),
                        recruiter.getName(),
                        recruiter.getEmail()
                );

        return new JobResponse(
                job.getId(),
                job.getTitle(),
                job.getDescription(),
                job.getLocation(),
                job.getEmploymentType(),
                job.getSalaryMin(),
                job.getSalaryMax(),
                job.getStatus(),
                job.getCreatedAt(),
                recruiterResponse
        );
    }
}