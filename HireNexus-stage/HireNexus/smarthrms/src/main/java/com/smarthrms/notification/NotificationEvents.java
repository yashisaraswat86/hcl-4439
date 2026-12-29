package com.smarthrms.notification;

import com.smarthrms.entity.Application;
import com.smarthrms.entity.Interview;
import com.smarthrms.entity.User;
import com.smarthrms.notification.NotificationEvent.Type;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class NotificationEvents {
    private final NotificationOutboxRepository outbox;
    private final boolean enabled;
    private final JsonMapper mapper = JsonMapper.builder().build();

    public NotificationEvents(NotificationOutboxRepository outbox,
                              @Value("${app.notifications.enabled:false}") boolean enabled) {
        this.outbox = outbox;
        this.enabled = enabled;
    }

    public void candidate(Type type, Application application) {
        if (!enabled) return;
        enqueue(type, application.getCandidate().getUser(), application.getJob().getTitle(), null, null);
    }

    public void recruiter(Type type, Application application) {
        if (!enabled) return;
        enqueue(type, application.getJob().getRecruiter(), application.getJob().getTitle(), null, null);
    }

    public void interview(Type type, Interview interview) {
        if (!enabled) return;
        Application application = interview.getApplication();
        String title = application.getJob().getTitle();
        String time = interview.getScheduledAt() == null ? null : interview.getScheduledAt().toString();
        String link = type == Type.INTERVIEW_CANCELLED ? null : interview.getMeetingLink();
        // A different UUID per delivery. Retries of one row reuse that row's UUID.
        User candidate = application.getCandidate().getUser();
        enqueue(type, candidate, title, time, link);
        User interviewer = interview.getInterviewer();
        if (interviewer != null && !interviewer.getEmail().equalsIgnoreCase(candidate.getEmail())) {
            enqueue(type, interviewer, title, time, link);
        }
    }

    // Reassignment changes only the interviewer, not the candidate's time or meeting.
    public void interviewerReassigned(Interview interview, User previous) {
        if (!enabled) return;
        String title = interview.getApplication().getJob().getTitle();
        String time = interview.getScheduledAt().toString();
        if (previous != null) enqueue(Type.INTERVIEW_CANCELLED, previous, title, time, null);
        enqueue(Type.INTERVIEW_SCHEDULED, interview.getInterviewer(), title, time, interview.getMeetingLink());
    }

    public void reminder(Interview interview) {
        if (!enabled) return;
        var app=interview.getApplication();
        var recipients=new java.util.ArrayList<User>();
        recipients.add(app.getCandidate().getUser());
        if(interview.getInterviewer()!=null && !interview.getInterviewer().getEmail().equalsIgnoreCase(recipients.getFirst().getEmail())) recipients.add(interview.getInterviewer());
        for(var user:recipients) {
            var e=new NotificationEvent(UUID.randomUUID(),Type.INTERVIEW_REMINDER,user.getEmail(),limit(user.getName(),200),limit(app.getJob().getTitle(),200),interview.getScheduledAt().toString(),interview.getMeetingLink(),interview.getId(),interview.getScheduleRevision());
            outbox.save(new NotificationOutbox(e,mapper.writeValueAsString(e),Instant.now()));
        }
    }

    private void enqueue(Type type, User recipient, String title, String time, String link) {
        // Keep producer fields within the consumer's existing validation limits.
        var event = new NotificationEvent(UUID.randomUUID(), type, recipient.getEmail(),
                limit(recipient.getName(), 200), limit(title, 200), time,
                link != null && link.length() <= 1000 ? link : null);
        outbox.save(new NotificationOutbox(event, mapper.writeValueAsString(event), Instant.now()));
    }

    private static String limit(String value, int max) {
        if (value.length() <= max) return value;
        int end = max;
        if (Character.isHighSurrogate(value.charAt(end - 1))) end--;
        return value.substring(0, end);
    }
}
