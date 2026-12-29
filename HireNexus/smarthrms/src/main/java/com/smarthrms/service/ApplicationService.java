
package com.smarthrms.service;

import com.smarthrms.dto.ApplicationResponse;
import com.smarthrms.recruitment.RecruitmentStore;
import org.springframework.transaction.annotation.Isolation;
import com.smarthrms.dto.RecruiterApplicationResponse;
import com.smarthrms.entity.Application;
import com.smarthrms.entity.Candidate;
import com.smarthrms.entity.Job;
import com.smarthrms.enums.ApplicationStatus;
import com.smarthrms.repository.ApplicationRepository;
import com.smarthrms.repository.CandidateRepository;
import com.smarthrms.repository.JobRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import com.smarthrms.notification.NotificationEvents;
import com.smarthrms.notification.NotificationEvent.Type;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ApplicationService {

    private final NotificationEvents notifications;
    private final RecruitmentStore recruitment;

    private final ApplicationRepository applicationRepository;
    private final CandidateRepository candidateRepository;
    private final JobRepository jobRepository;
    private final ResumeStorageService resumeStorageService;

    public ApplicationService(
            ApplicationRepository applicationRepository,
            CandidateRepository candidateRepository,
            JobRepository jobRepository,
            ResumeStorageService resumeStorageService,
            NotificationEvents notifications, RecruitmentStore recruitment) {

        this.applicationRepository = applicationRepository;
        this.candidateRepository = candidateRepository;
        this.jobRepository = jobRepository;
        this.resumeStorageService = resumeStorageService;
        this.notifications = notifications;
        this.recruitment = recruitment;
    }

    @Transactional
    public ApplicationResponse applyToJob(String email, Long jobId) {

        Candidate candidate = candidateRepository.findByUser_Email(email)
                .orElseThrow(() ->
                        new EntityNotFoundException("Candidate profile not found"));

        Job job = jobRepository.findById(jobId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Job not found"));

        if (!"PUBLISHED".equals(job.getStatus())) {
            throw new IllegalStateException("Job is not published");
        }

        if (applicationRepository.existsByCandidate_IdAndJob_Id(
                candidate.getId(), job.getId())) {
            throw new IllegalStateException(
                    "You have already applied for this job");
        }

        Application application = new Application();
        application.setCandidate(candidate);
        application.setJob(job);

        Application saved = applicationRepository.save(application);
        notifications.candidate(Type.APPLICATION_SUBMITTED, saved);
        recruitment.audit(saved.getId(),"APPLICATION",saved.getId(),email,"SUBMITTED",null,"APPLIED");
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> getCandidateApplications(String email) {

        Candidate candidate = candidateRepository.findByUser_Email(email)
                .orElseThrow(() ->
                        new EntityNotFoundException("Candidate profile not found"));

        Long candidateId = candidate.getId();

        return applicationRepository.findByCandidate_Id(candidateId)
                .stream()
                .map(application -> new ApplicationResponse(
                        application.getId(),
                        application.getJob().getId(),
                        application.getJob().getTitle(),
                        application.getStatus().name(),
                        application.getAppliedAt()
                ))
                .toList();
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ApplicationResponse updateApplicationStatus(
            Long applicationId,
            ApplicationStatus newStatus,
            String email,
            boolean isAdmin) {

        if (newStatus == null) {
            throw new IllegalArgumentException(
                    "Application status cannot be null");
        }

        Application application = applicationRepository.findForUpdate(applicationId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Application not found"));

        if (!isAdmin &&
                (application.getJob().getRecruiter() == null ||
                        !Objects.equals(
                                application.getJob().getRecruiter().getEmail(), email))) {
            throw new AccessDeniedException(
                    "You are not authorized to update this application");
        }

        ApplicationStatus currentStatus = application.getStatus();
        if(currentStatus == newStatus) return toResponse(application);
        if(newStatus == ApplicationStatus.HIRED)
            throw new IllegalStateException("Hiring requires an accepted offer");
        if(newStatus == ApplicationStatus.SELECTED || newStatus == ApplicationStatus.REJECTED || newStatus == ApplicationStatus.WITHDRAWN)
            recruitment.requireNoActiveInterviews(applicationId);
        if(newStatus == ApplicationStatus.REJECTED || newStatus == ApplicationStatus.WITHDRAWN) {
            Long open = recruitment.jdbc().queryForObject("SELECT COUNT(*) FROM offers WHERE application_id=? AND status='OFFERED'",Long.class,applicationId);
            if(open!=null && open>0) throw new IllegalStateException("Withdraw the outstanding offer before closing this application");
        }

        boolean validTransition = switch (currentStatus) {

            case APPLIED ->
                    newStatus == ApplicationStatus.SHORTLISTED ||
                            newStatus == ApplicationStatus.REJECTED ||
                            newStatus == ApplicationStatus.WITHDRAWN;

            case SHORTLISTED ->
                    newStatus == ApplicationStatus.INTERVIEW ||
                            newStatus == ApplicationStatus.REJECTED ||
                            newStatus == ApplicationStatus.WITHDRAWN;

            case INTERVIEW ->
                    newStatus == ApplicationStatus.SELECTED ||
                            newStatus == ApplicationStatus.REJECTED ||
                            newStatus == ApplicationStatus.WITHDRAWN;

            case SELECTED ->
                    newStatus == ApplicationStatus.REJECTED || newStatus == ApplicationStatus.WITHDRAWN;

            case REJECTED, WITHDRAWN, HIRED -> false;
        };

        if (!validTransition) {
            throw new IllegalArgumentException(
                    "Invalid status transition: " +
                            currentStatus + " -> " + newStatus
            );
        }

        application.setStatus(newStatus);
        recruitment.audit(applicationId,"APPLICATION",applicationId,email,"STATUS_CHANGED",currentStatus.name(),newStatus.name());
        if(newStatus==ApplicationStatus.SELECTED||newStatus==ApplicationStatus.REJECTED||newStatus==ApplicationStatus.WITHDRAWN)
            recruitment.jdbc().update("UPDATE hn_booking_invite SET state='CLOSED' WHERE application_id=? AND state='OPEN'",applicationId);
        if (newStatus == ApplicationStatus.SHORTLISTED) {
            notifications.candidate(Type.APPLICATION_SHORTLISTED, application);
        } else if (newStatus == ApplicationStatus.REJECTED) {
            notifications.candidate(Type.APPLICATION_REJECTED, application);
        }

        return new ApplicationResponse(
                application.getId(),
                application.getJob().getId(),
                application.getJob().getTitle(),
                application.getStatus().name(),
                application.getAppliedAt()
        );
    }

    @Transactional(readOnly = true)
    public Resource downloadCandidateResume(
            Long applicationId, String email) {

        Application application = applicationRepository
                .findById(applicationId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Application not found"
                ));

        Job job = application.getJob();

        // Verify recruiter ownership
        if (job.getRecruiter() == null ||
                !Objects.equals(job.getRecruiter().getEmail(), email)) {

            throw new AccessDeniedException(
                    "You are not authorized to access this resume"
            );
        }

        // Retrieve candidate
        Candidate candidate = application.getCandidate();

        // Retrieve resume
        return resumeStorageService.loadResume(
                candidate.getResumePath()
        );
    }
    @Transactional(readOnly = true)
    public List<RecruiterApplicationResponse> getJobApplications(
            Long jobId, String email, boolean isAdmin) {
        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new EntityNotFoundException("Job not found"));
        if (!isAdmin && (job.getRecruiter() == null ||
                !Objects.equals(job.getRecruiter().getEmail(), email))) {
            throw new AccessDeniedException("You are not authorized to view these applications");
        }
        return applicationRepository.findByJob_Id(jobId).stream()
                .map(this::toRecruiterResponse).toList();
    }

    @Transactional(readOnly = true)
    public ApplicationResponse getApplication(Long id, String email,
                                              boolean isAdmin, boolean isRecruiter) {
        Application application = applicationRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Application not found"));
        boolean owner = isRecruiter
                ? application.getJob().getRecruiter() != null &&
                Objects.equals(application.getJob().getRecruiter().getEmail(), email)
                : Objects.equals(application.getCandidate().getUser().getEmail(), email);
        if (!isAdmin && !owner) {
            throw new AccessDeniedException("You are not authorized to view this application");
        }
        return toResponse(application);
    }

    private ApplicationResponse toResponse(Application application) {
        return new ApplicationResponse(application.getId(), application.getJob().getId(),
                application.getJob().getTitle(), application.getStatus().name(),
                application.getAppliedAt());
    }

    private RecruiterApplicationResponse toRecruiterResponse(Application application) {
        Candidate candidate = application.getCandidate();
        return new RecruiterApplicationResponse(application.getId(), application.getJob().getId(),
                application.getJob().getTitle(), candidate.getId(), candidate.getUser().getName(),
                candidate.getUser().getEmail(), candidate.getSkills(),
                candidate.getResumePath() != null && !candidate.getResumePath().isBlank(),
                application.getStatus().name(), application.getAppliedAt());
    }
}
