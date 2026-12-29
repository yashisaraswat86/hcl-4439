package com.smarthrms.repository;

import com.smarthrms.entity.Offer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OfferRepository extends JpaRepository<Offer, Long> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select o from Offer o where o.id = :id")
    Optional<Offer> findForUpdate(@org.springframework.data.repository.query.Param("id") Long id);

    @org.springframework.data.jpa.repository.Query("select o.application.id from Offer o where o.id = :id")
    Optional<Long> findApplicationId(@org.springframework.data.repository.query.Param("id") Long id);

    Optional<Offer> findByApplication_Id(Long applicationId);

    boolean existsByApplication_Id(Long applicationId);
}