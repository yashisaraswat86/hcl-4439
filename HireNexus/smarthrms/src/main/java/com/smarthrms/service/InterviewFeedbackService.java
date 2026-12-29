package com.smarthrms.service;

import com.smarthrms.entity.Interview;
import com.smarthrms.entity.InterviewFeedback;
import com.smarthrms.entity.User;
import com.smarthrms.enums.Recommendation;
import com.smarthrms.enums.Role;
import com.smarthrms.repository.InterviewFeedbackRepository;
import com.smarthrms.repository.InterviewRepository;
import com.smarthrms.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import com.smarthrms.recruitment.RecruitmentStore;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Service
public class InterviewFeedbackService {

    private final InterviewFeedbackRepository feedbackRepository;
    private final RecruitmentStore recruitment;
    private final InterviewRepository interviewRepository;
    private final UserRepository userRepository;

    public InterviewFeedbackService(
            InterviewFeedbackRepository feedbackRepository,
            InterviewRepository interviewRepository,
            UserRepository userRepository, RecruitmentStore recruitment) {

        this.feedbackRepository = feedbackRepository;
        this.interviewRepository = interviewRepository;
        this.userRepository = userRepository;
        this.recruitment = recruitment;
    }

    @Transactional
    public InterviewFeedback submitFeedback(
            Long interviewId,
            String email,
            Integer technicalRating,
            Integer communicationRating,
            String strengths,
            String improvementAreas,
            String comments,
            Recommendation recommendation) {

        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Interview not found"));

        User interviewer = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new EntityNotFoundException("Interviewer not found"));

        if (interviewer.getRole() != Role.INTERVIEWER) {

            throw new AccessDeniedException(
                    "Only interviewers can submit feedback");
        }

        if (interview.getInterviewer() == null ||
                !Objects.equals(
                        interview.getInterviewer().getId(),
                        interviewer.getId())) {

            throw new AccessDeniedException(
                    "You are not assigned to this interview");
        }

        if (interview.getStatus() != com.smarthrms.enums.InterviewStatus.COMPLETED) {
            throw new IllegalStateException("Interview must be completed before feedback");
        }

        if (technicalRating == null ||
                technicalRating < 1 || technicalRating > 5) {

            throw new IllegalArgumentException(
                    "Technical rating must be between 1 and 5");
        }

        if (communicationRating == null ||
                communicationRating < 1 || communicationRating > 5) {

            throw new IllegalArgumentException(
                    "Communication rating must be between 1 and 5");
        }

        if (recommendation == null) {

            throw new IllegalArgumentException(
                    "Recommendation is required");
        }

        boolean alreadySubmitted =
                feedbackRepository.existsByInterview_IdAndInterviewer_Id(
                        interviewId, interviewer.getId());

        if (alreadySubmitted) {

            throw new IllegalStateException(
                    "You have already submitted feedback for this interview");
        }

        InterviewFeedback feedback = new InterviewFeedback();

        feedback.setInterview(interview);
        feedback.setInterviewer(interviewer);
        feedback.setTechnicalRating(technicalRating);
        feedback.setCommunicationRating(communicationRating);
        feedback.setStrengths(strengths);
        feedback.setImprovementAreas(improvementAreas);
        feedback.setComments(comments);
        feedback.setRecommendation(recommendation);

        InterviewFeedback saved=feedbackRepository.save(feedback);
        recruitment.audit(interview.getApplication().getId(),"FEEDBACK",saved.getId(),email,"SUBMITTED",null,"COMPLETED");
        return saved;
    }

    @Transactional(readOnly = true)
    public List<InterviewFeedback> getFeedbackByInterview(
            Long interviewId,
            String email) {

        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Interview not found"));

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new EntityNotFoundException("User not found"));

        boolean hasAccess = false;

        if (user.getRole() == Role.ADMIN) {

            hasAccess = true;

        } else if (user.getRole() == Role.RECRUITER) {

            hasAccess =
                    interview.getApplication().getJob().getRecruiter() != null &&
                            Objects.equals(
                                    interview.getApplication().getJob()
                                            .getRecruiter().getId(),
                                    user.getId());

        } else if (user.getRole() == Role.INTERVIEWER) {

            hasAccess =
                    interview.getInterviewer() != null &&
                            Objects.equals(
                                    interview.getInterviewer().getId(),
                                    user.getId());
        }

        if (!hasAccess) {

            throw new AccessDeniedException(
                    "You are not authorized to view this feedback");
        }

        return feedbackRepository
                .findByInterview_IdOrderBySubmittedAtDesc(interviewId);
    }
}