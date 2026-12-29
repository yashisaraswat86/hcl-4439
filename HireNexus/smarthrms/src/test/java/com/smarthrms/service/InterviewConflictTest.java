package com.smarthrms.service;
import org.junit.jupiter.api.Test;

class InterviewConflictTest {
    @Test void manualBookingValidation() { InterviewConflictChecks.manualBookingValidation(); }
    @Test void overlapBoundaries() { InterviewConflictChecks.overlapBoundaries(); }
    @Test void participantAndSelfExclusion() { InterviewConflictChecks.participantAndSelfExclusion(); }
    @Test void midnightAndMergedAvailability() { InterviewConflictChecks.midnightAndMergedAvailability(); }
    @Test void rejectsScheduleForBothParticipants() { InterviewConflictChecks.rejectsScheduleForBothParticipants(); }
    @Test void allowsFreeScheduleAndRejectsClosedApplication() { InterviewConflictChecks.allowsFreeScheduleAndRejectsClosedApplication(); }
    @Test void rescheduleRejectsConflictAndIgnoresOwnRecord() { InterviewConflictChecks.rescheduleRejectsConflictAndIgnoresOwnRecord(); }
    @Test void reassignRejectsConflictAndNotifiesCorrectly() { InterviewConflictChecks.reassignRejectsConflictAndNotifiesCorrectly(); }
    @Test void closedInterviewsCannotBeRebooked() { InterviewConflictChecks.closedInterviewsCannotBeRebooked(); }
}
