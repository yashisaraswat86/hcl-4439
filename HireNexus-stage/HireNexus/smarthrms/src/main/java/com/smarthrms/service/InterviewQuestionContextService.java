
package com.smarthrms.service;

import com.smarthrms.enums.InterviewStatus;
import com.smarthrms.repository.InterviewRepository;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Objects;

@Service
public class InterviewQuestionContextService {

    private final InterviewRepository interviewRepository;

    public InterviewQuestionContextService(
            InterviewRepository interviewRepository) {

        this.interviewRepository = interviewRepository;
    }

    @Transactional(readOnly = true)
    public JobContext getContext(
            Long interviewId, String email) {

        var interview = interviewRepository
                .findById(interviewId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Interview not found"
                ));

        if (interview.getInterviewer() == null ||
                !Objects.equals(
                        interview.getInterviewer().getEmail(),
                        email)) {

            throw new AccessDeniedException(
                    "You are not assigned to this interview"
            );
        }

        if (interview.getStatus() != InterviewStatus.SCHEDULED &&
                interview.getStatus() != InterviewStatus.RESCHEDULED) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Interview is not active"
            );
        }

        var job = interview.getApplication().getJob();

        return new JobContext(
                job.getTitle(),
                job.getDescription()
        );
    }

    public record JobContext(
            String title,
            String description
    ) {}
}

