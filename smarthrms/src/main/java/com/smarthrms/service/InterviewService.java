package com.smarthrms.service;

import com.smarthrms.entity.Application;
import com.smarthrms.entity.Interview;
import com.smarthrms.entity.User;
import com.smarthrms.enums.InterviewStatus;
import com.smarthrms.enums.Role;
import com.smarthrms.repository.ApplicationRepository;
import com.smarthrms.repository.InterviewRepository;
import com.smarthrms.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
public class InterviewService {

    private final InterviewRepository interviewRepository;
    private final ApplicationRepository applicationRepository;
    private final UserRepository userRepository;

    public InterviewService(
            InterviewRepository interviewRepository,
            ApplicationRepository applicationRepository,
            UserRepository userRepository) {

        this.interviewRepository = interviewRepository;
        this.applicationRepository = applicationRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public Interview scheduleInterview(
            Long applicationId,
            LocalDateTime scheduledAt,
            Integer durationMinutes,
            String meetingLink,
            Long interviewerId,
            String email,
            boolean isAdmin) {

        Application application = applicationRepository
                .findById(applicationId)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Application not found"));

        if (!isAdmin &&
                (application.getJob().getRecruiter() == null ||
                        !Objects.equals(
                                application.getJob()
                                        .getRecruiter().getEmail(),
                                email))) {

            throw new AccessDeniedException(
                    "You are not authorized to schedule an interview for this application");
        }

        if (scheduledAt == null ||
                !scheduledAt.isAfter(LocalDateTime.now())) {

            throw new IllegalArgumentException(
                    "Interview must be scheduled for a future date and time");
        }

        if (durationMinutes == null || durationMinutes <= 0) {

            throw new IllegalArgumentException(
                    "Interview duration must be greater than zero");
        }

        if (interviewerId == null || interviewerId <= 0) {

            throw new IllegalArgumentException(
                    "Valid interviewer ID is required");
        }

        User interviewer = userRepository
                .findById(interviewerId)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Interviewer not found"));

        if (interviewer.getRole() != Role.INTERVIEWER) {

            throw new IllegalArgumentException(
                    "Selected user is not an interviewer");
        }

        Interview interview = new Interview();

        interview.setApplication(application);
        interview.setInterviewer(interviewer);
        interview.setScheduledAt(scheduledAt);
        interview.setDurationMinutes(durationMinutes);
        interview.setMeetingLink(meetingLink);
        interview.setStatus(InterviewStatus.SCHEDULED);

        return interviewRepository.save(interview);
    }

    @Transactional(readOnly = true)
    public List<Interview> getInterviewsByApplication(
            Long applicationId,
            String email,
            boolean isAdmin,
            boolean isRecruiter) {

        Application application = applicationRepository
                .findById(applicationId)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Application not found"));

        if (!isAdmin) {

            boolean hasAccess;

            if (isRecruiter) {

                hasAccess =
                        application.getJob().getRecruiter() != null &&
                                Objects.equals(
                                        application.getJob()
                                                .getRecruiter().getEmail(),
                                        email);

            } else {

                hasAccess =
                        application.getCandidate() != null &&
                                application.getCandidate().getUser() != null &&
                                Objects.equals(
                                        application.getCandidate()
                                                .getUser().getEmail(),
                                        email);
            }

            if (!hasAccess) {

                throw new AccessDeniedException(
                        "You are not authorized to view these interviews");
            }
        }

        return interviewRepository
                .findByApplication_Id(applicationId);
    }

    @Transactional
    public Interview updateInterviewStatus(
            Long interviewId,
            InterviewStatus newStatus,
            String email,
            boolean isAdmin) {

        if (newStatus == null) {

            throw new IllegalArgumentException(
                    "Interview status cannot be null");
        }

        Interview interview = interviewRepository
                .findById(interviewId)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Interview not found"));

        if (!isAdmin &&
                (interview.getApplication()
                        .getJob().getRecruiter() == null ||
                        !Objects.equals(
                                interview.getApplication().getJob()
                                        .getRecruiter().getEmail(),
                                email))) {

            throw new AccessDeniedException(
                    "You are not authorized to update this interview");
        }

        if (newStatus == InterviewStatus.RESCHEDULED) {
            throw new IllegalArgumentException("Use the reschedule endpoint to change interview time");
        }
        InterviewStatus currentStatus = interview.getStatus();

        if (currentStatus == newStatus) {
            return interview;
        }

        if (currentStatus == InterviewStatus.COMPLETED ||
                currentStatus == InterviewStatus.CANCELLED) {

            throw new IllegalArgumentException(
                    "Cannot update a completed or cancelled interview");
        }

        boolean validTransition =
                (currentStatus == InterviewStatus.SCHEDULED &&
                        (newStatus == InterviewStatus.RESCHEDULED ||
                                newStatus == InterviewStatus.COMPLETED ||
                                newStatus == InterviewStatus.CANCELLED))
                        ||
                        (currentStatus == InterviewStatus.RESCHEDULED &&
                                (newStatus == InterviewStatus.COMPLETED ||
                                        newStatus == InterviewStatus.CANCELLED));

        if (!validTransition) {

            throw new IllegalArgumentException(
                    "Invalid interview status transition");
        }

        interview.setStatus(newStatus);

        return interviewRepository.save(interview);
    }

    @Transactional(readOnly = true)
    public List<Interview> getAssignedInterviews(String email) {
        return interviewRepository.findByInterviewer_EmailOrderByScheduledAtAsc(email);
    }

    private Interview ownedInterview(Long id, String email, boolean admin) {
        Interview interview = interviewRepository.findById(id).orElseThrow(() -> new EntityNotFoundException("Interview not found"));
        if (!admin && !Objects.equals(interview.getApplication().getJob().getRecruiter().getEmail(), email)) {
            throw new AccessDeniedException("You do not own this interview");
        }
        return interview;
    }

    @Transactional
    public Interview assignInterviewer(Long id, Long interviewerId, String email, boolean admin) {
        Interview interview = ownedInterview(id, email, admin);
        if (interview.getStatus() == InterviewStatus.CANCELLED || (interview.getStatus() == InterviewStatus.COMPLETED && interview.getInterviewer() != null)) {
            throw new IllegalStateException("Cannot change interviewer for this interview");
        }
        User user = userRepository.findById(interviewerId).orElseThrow(() -> new EntityNotFoundException("Interviewer not found"));
        if (user.getRole() != Role.INTERVIEWER) throw new IllegalArgumentException("Selected user is not an interviewer");
        interview.setInterviewer(user);
        return interviewRepository.save(interview);
    }

    @Transactional
    public Interview reschedule(Long id, LocalDateTime time, String email, boolean admin) {
        Interview interview = ownedInterview(id, email, admin);
        if (interview.getStatus() == InterviewStatus.COMPLETED || interview.getStatus() == InterviewStatus.CANCELLED) throw new IllegalStateException("Interview is closed");
        if (time == null || !time.isAfter(LocalDateTime.now())) throw new IllegalArgumentException("New time must be in the future");
        interview.setScheduledAt(time);
        interview.setStatus(InterviewStatus.RESCHEDULED);
        return interviewRepository.save(interview);
    }
}
