package com.hirenexus.notification.service;

import com.hirenexus.notification.event.NotificationEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

@Component
public class EmailTemplate {
    public record Message(String subject, String body, String htmlBody) {}

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMMM uuuu, h:mm a", Locale.ENGLISH);
    private final String portalUrl;
    private final String timeZoneLabel;

    public EmailTemplate(@Value("${NOTIFICATION_PORTAL_URL:}") String portalUrl,
                         @Value("${NOTIFICATION_TIME_ZONE_LABEL:}") String timeZoneLabel) {
        this.portalUrl = safeLink(portalUrl, true);
        this.timeZoneLabel = timeZoneLabel == null ? "" : timeZoneLabel.trim();
    }

    public Message render(NotificationEvent e) {
        String title = switch (e.eventType()) {
            case APPLICATION_SUBMITTED -> "Application received";
            case APPLICATION_SHORTLISTED -> "Application shortlisted";
            case APPLICATION_REJECTED -> "Application update";
            case INTERVIEW_SCHEDULED -> "Interview scheduled";
            case INTERVIEW_RESCHEDULED -> "Interview rescheduled";
            case INTERVIEW_CANCELLED -> "Interview cancelled";
            case INTERVIEW_REMINDER -> "Interview reminder";
            case OFFER_RELEASED -> "Offer available";
            case OFFER_ACCEPTED -> "Offer accepted";
            case OFFER_REJECTED -> "Offer declined";
            case EMPLOYEE_ONBOARDED -> "Welcome to the team";
            case INTERVIEW_INVITATION -> "Choose your interview slot";
            case INTERVIEW_RESCHEDULE_REQUEST -> "Interview reschedule requested";
            case OFFER_EXPIRING -> "Offer response reminder";
            case OFFER_EXPIRED -> "Offer expired";
        };
        String detail = switch (e.eventType()) {
            case APPLICATION_SUBMITTED -> "Thank you for applying. We have received your application and will share updates as the recruitment process progresses.";
            case APPLICATION_SHORTLISTED -> "Your application has been shortlisted. Please check your dashboard for the next steps.";
            case APPLICATION_REJECTED -> "Thank you for your interest and the time you invested. Your application has not been selected to proceed for this role.";
            case INTERVIEW_SCHEDULED -> "An interview has been scheduled. Please review the details below and check HireNexus before joining.";
            case INTERVIEW_RESCHEDULED -> "Your interview schedule has changed. Please review the updated details below.";
            case INTERVIEW_REMINDER -> "Your interview is coming up. Please review the interview details.";
            case INTERVIEW_CANCELLED -> "The interview has been cancelled. Please check HireNexus for any further updates.";
            case OFFER_RELEASED -> "An employment offer is now available in your HireNexus dashboard. Please review the terms and respond before the validity date.";
            case OFFER_ACCEPTED -> "The candidate has accepted the employment offer. Please review the application and proceed with the next onboarding steps.";
            case OFFER_REJECTED -> "The candidate has declined the employment offer. Please review the application for the next steps.";
            case INTERVIEW_INVITATION -> "Sign in to HireNexus and open Booking to choose an available interview time.";
            case INTERVIEW_RESCHEDULE_REQUEST -> "A candidate requested a change to their interview. Review the request in HireNexus.";
            case OFFER_EXPIRING -> "Your offer is approaching its response deadline. Review the validity date in HireNexus.";
            case OFFER_EXPIRED -> "The offer response deadline has passed. Please see HireNexus for details.";
            case EMPLOYEE_ONBOARDED -> "Congratulations! Your onboarding has been initiated. Please check HireNexus for the next steps.";
        };

        boolean interviewDetails = switch (e.eventType()) {
            case INTERVIEW_SCHEDULED, INTERVIEW_RESCHEDULED, INTERVIEW_REMINDER -> true;
            default -> false;
        };
        String name = e.recipientName() == null || e.recipientName().isBlank() ? "there" : e.recipientName();
        String job = e.jobTitle() == null || e.jobTitle().isBlank() ? "See your dashboard" : e.jobTitle();
        String schedule = interviewDetails ? formatSchedule(e.scheduledAt()) : "";
        String meeting = interviewDetails ? safeLink(e.meetingLink(), false) : "";
        StringBuilder plain = new StringBuilder("Hello ").append(name).append(",\n\n")
                .append(detail).append("\n\nRole: ").append(job);
        StringBuilder detailsHtml = new StringBuilder(detailRow("Role", job));
        if (interviewDetails) {
            plain.append("\nScheduled time: ").append(schedule);
            detailsHtml.append(detailRow("Scheduled time", schedule));
            if (!meeting.isEmpty()) plain.append("\nMeeting link: ").append(meeting);
            else plain.append("\nMeeting link: Check your dashboard");
        }
        if (!portalUrl.isEmpty()) plain.append("\n\nHireNexus: ").append(portalUrl);
        plain.append("\n\nPlease check HireNexus for details.\n\nRegards,\nThe HireNexus Team");
        String buttons = (meeting.isEmpty() ? "" : button("Join interview", meeting))
                + (portalUrl.isEmpty() ? "" : button("Open HireNexus", portalUrl));

        String html = """
                <!doctype html>
                <html lang="en">
                <head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>%s</title></head>
                <body style="margin:0;padding:0;background:#f5f3ee;font-family:Arial,Helvetica,sans-serif;color:#192b40;">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#f5f3ee;">
                  <tr><td align="center" style="padding:28px 12px;">
                    <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:600px;background:#ffffff;border:1px solid #e5e1d8;border-radius:12px;">
                      <tr><td style="background:#192b40;border-bottom:4px solid #b89b60;padding:24px 28px;color:#ffffff;">
                        <div style="font-size:25px;font-weight:bold;letter-spacing:-0.5px;">Hire<span style="color:#d7b779;">Nexus</span></div>
                        <div style="font-size:12px;letter-spacing:1.4px;color:#e8dfcf;margin-top:5px;">PEOPLE OPERATIONS</div>
                      </td></tr>
                      <tr><td style="padding:30px 28px;">
                        <h1 style="font-size:25px;line-height:1.3;color:#192b40;margin:0 0 22px;">%s</h1>
                        <p style="font-size:15px;line-height:1.6;margin:0 0 12px;">Hello %s,</p>
                        <p style="font-size:15px;line-height:1.65;margin:0 0 20px;color:#36475b;">%s</p>
                        <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#f8f6f0;border:1px solid #e8e2d5;border-radius:8px;">%s</table>
                        %s
                        <p style="font-size:14px;line-height:1.6;color:#36475b;margin:24px 0 0;">Regards,<br><strong>The HireNexus Team</strong></p>
                      </td></tr>
                      <tr><td style="padding:18px 28px;background:#f8f6f0;border-top:1px solid #e8e2d5;color:#647084;font-size:12px;line-height:1.6;">
                        This is an automated recruitment notification. Check your HireNexus dashboard for the latest information.
                      </td></tr>
                    </table>
                  </td></tr>
                </table>
                </body></html>
                """.formatted(escape(title), escape(title), escape(name), escape(detail), detailsHtml, buttons);
        return new Message("HireNexus | " + title, plain.toString(), html);
    }

    private String formatSchedule(String raw) {
        if (raw == null || raw.isBlank()) return "See your dashboard";
        try {
            String value = LocalDateTime.parse(raw).format(DATE_FORMAT);
            return timeZoneLabel.isEmpty() ? value : value + " (" + timeZoneLabel + ")";
        } catch (DateTimeParseException ex) {
            // Preserve legacy values or values with explicit offsets instead of guessing the timezone.
            return raw;
        }
    }

    private static String detailRow(String label, String value) {
        return "<tr><td style=\"padding:12px 16px;border-bottom:1px solid #e8e2d5;\">"
                + "<div style=\"font-size:12px;color:#657184;margin-bottom:5px;\">" + escape(label) + "</div>"
                + "<div style=\"font-size:15px;font-weight:bold;color:#192b40;overflow-wrap:anywhere;\">"
                + escape(value) + "</div></td></tr>";
    }

    private static String button(String label, String link) {
        return "<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" style=\"margin-top:16px;\">"
                + "<tr><td style=\"background:#192b40;border-radius:6px;\"><a href=\"" + escape(link)
                + "\" style=\"display:inline-block;padding:12px 18px;color:#ffffff;text-decoration:none;font-size:14px;font-weight:bold;\">"
                + escape(label) + "</a></td></tr></table>";
    }

    private static String safeLink(String raw, boolean allowLocalHttp) {
        if (raw == null || raw.isBlank()) return "";
        try {
            URI uri = URI.create(raw.trim());
            String host = uri.getHost();
            if (host == null || uri.getUserInfo() != null) return "";
            boolean secure = "https".equalsIgnoreCase(uri.getScheme());
            boolean local = allowLocalHttp && "http".equalsIgnoreCase(uri.getScheme())
                    && ("localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host));
            return secure || local ? uri.toASCIIString() : "";
        } catch (IllegalArgumentException ex) {
            return "";
        }
    }

    private static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
}
