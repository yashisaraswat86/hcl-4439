package com.smarthrms.repository;

import com.smarthrms.entity.Interview;
import org.springframework.data.jpa.repository.JpaRepository;

import com.smarthrms.dto.InterviewWindow;
import com.smarthrms.enums.InterviewStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Optional;
import java.util.List;

public interface InterviewRepository extends JpaRepository<Interview, Long> {

    @Query("select i.application.id from Interview i where i.id = :id")
    Optional<Long> findApplicationId(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Interview i where i.id = :id")
    Optional<Interview> findForUpdate(@Param("id") Long id);

    // Scalar projection: no loading candidate names or other private fields.
    // No row locks here: participant locks serialize writes, and READ_COMMITTED
    // ensures this query sees bookings committed by the preceding lock holder.
    @Query("""
        select new com.smarthrms.dto.InterviewWindow(i.id, u.id, c.id, i.scheduledAt, i.durationMinutes)
        from Interview i
        left join i.interviewer u
        join i.application a
        join a.candidate c
        where i.status in :statuses
          and i.scheduledAt < :end
          and (u.id = :interviewerId or c.id = :candidateId)
        order by i.scheduledAt
        """)
    List<InterviewWindow> findActiveWindowsBefore(
            @Param("interviewerId") Long interviewerId,
            @Param("candidateId") Long candidateId,
            @Param("statuses") Collection<InterviewStatus> statuses,
            @Param("end") LocalDateTime end);

    List<Interview> findByInterviewer_EmailOrderByScheduledAtAsc(String email);

    List<Interview> findByApplication_Id(Long applicationId);
}

