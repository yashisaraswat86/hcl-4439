package com.smarthrms.service;

import com.smarthrms.dto.InterviewBusySlot;
import com.smarthrms.dto.InterviewWindow;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class InterviewSchedulingRules {
    private InterviewSchedulingRules() {}

    public static LocalDateTime end(LocalDateTime start, Integer duration) {
        if (start == null || duration == null || duration <= 0) {
            throw new IllegalArgumentException("Interview time and positive duration are required");
        }
        try {
            return start.plusMinutes(duration);
        } catch (java.time.DateTimeException | ArithmeticException ex) {
            throw new IllegalArgumentException("Interview end time is invalid", ex);
        }
    }

    public static boolean overlaps(LocalDateTime start, LocalDateTime end,
                                   LocalDateTime otherStart, LocalDateTime otherEnd) {
        return start.isBefore(otherEnd) && end.isAfter(otherStart);
    }

    private static LocalDateTime existingEnd(InterviewWindow w) {
        try {
            return end(w.start(), w.durationMinutes());
        } catch (IllegalArgumentException ex) {
            // Legacy invalid records have an unknown end: fail safely instead of treating them as free.
            throw new IllegalStateException("An existing active interview has an invalid duration; ask an administrator to correct or cancel it");
        }
    }

    public static void requireAvailable(List<InterviewWindow> windows, Long interviewerId,
                                        Long candidateId, Long excludeId,
                                        LocalDateTime start, LocalDateTime end) {
        for (InterviewWindow w : windows) {
            if (excludeId != null && Objects.equals(w.id(), excludeId)) continue;
            boolean sameInterviewer = interviewerId != null && interviewerId.equals(w.interviewerId());
            boolean sameCandidate = candidateId != null && candidateId.equals(w.candidateId());
            if (!sameInterviewer && !sameCandidate) continue;
            if (overlaps(start, end, w.start(), existingEnd(w))) {
                throw new IllegalStateException(sameInterviewer
                        ? "The interviewer is already booked during the selected time slot. Choose another time or interviewer."
                        : "The candidate has another interview during the selected time slot. Choose another time.");
            }
        }
    }

    public static List<InterviewBusySlot> busySlots(List<InterviewWindow> windows,
                                                    LocalDateTime dayStart, LocalDateTime dayEnd) {
        List<InterviewBusySlot> slots = new ArrayList<>();
        for (InterviewWindow w : windows) {
            LocalDateTime end = existingEnd(w);
            if (!overlaps(dayStart, dayEnd, w.start(), end)) continue;
            slots.add(new InterviewBusySlot(w.start().isBefore(dayStart) ? dayStart : w.start(),
                    end.isAfter(dayEnd) ? dayEnd : end));
        }
        slots.sort(Comparator.comparing(InterviewBusySlot::start));
        // Merge even existing overlapping or adjacent records, exposing only busy periods.
        List<InterviewBusySlot> merged = new ArrayList<>();
        for (InterviewBusySlot slot : slots) {
            if (!merged.isEmpty() && !slot.start().isAfter(merged.getLast().end())) {
                InterviewBusySlot last = merged.removeLast();
                merged.add(new InterviewBusySlot(last.start(),
                        last.end().isAfter(slot.end()) ? last.end() : slot.end()));
            } else {
                merged.add(slot);
            }
        }
        return List.copyOf(merged);
    }
}
