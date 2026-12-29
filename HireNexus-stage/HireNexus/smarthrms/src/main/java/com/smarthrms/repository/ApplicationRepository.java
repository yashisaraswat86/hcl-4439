
package com.smarthrms.repository;

import com.smarthrms.entity.Application;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ApplicationRepository extends JpaRepository<Application, Long> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select a from Application a where a.id = :id")
    java.util.Optional<Application> findForUpdate(@org.springframework.data.repository.query.Param("id") Long id);

    List<Application> findByCandidate_Id(Long candidateId);

    List<Application> findByJob_Id(Long jobId);

    boolean existsByCandidate_IdAndJob_Id(Long candidateId, Long jobId);
}