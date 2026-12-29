package com.smarthrms.service;

import com.smarthrms.entity.Application;
import com.smarthrms.recruitment.RecruitmentStore;
import com.smarthrms.repository.UserRepository;
import org.springframework.transaction.annotation.Isolation;
import com.smarthrms.entity.Offer;
import com.smarthrms.enums.ApplicationStatus;
import com.smarthrms.enums.OfferStatus;
import com.smarthrms.repository.ApplicationRepository;
import com.smarthrms.repository.OfferRepository;

import jakarta.persistence.EntityNotFoundException;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import com.smarthrms.notification.NotificationEvents;
import com.smarthrms.notification.NotificationEvent.Type;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

@Service
public class OfferService {

    private final NotificationEvents notifications;
    private final RecruitmentStore recruitment;
    private final UserRepository users;

    private final OfferRepository offerRepository;
    private final ApplicationRepository applicationRepository;

    public OfferService(
            OfferRepository offerRepository,
            ApplicationRepository applicationRepository,
            NotificationEvents notifications, RecruitmentStore recruitment, UserRepository users) {
        this.offerRepository = offerRepository;
        this.applicationRepository = applicationRepository;
        this.notifications = notifications;
        this.recruitment = recruitment;
        this.users = users;
    }

    // Create a new offer
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Offer createOffer(
            Long applicationId,
            BigDecimal offeredSalary,
            LocalDate joiningDate,
            LocalDate validUntil,
            String email,
            boolean isAdmin) {

        Application application = applicationRepository
                .findForUpdate(applicationId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Application not found"));

        if (!isAdmin &&
                !application.getJob().getRecruiter().getEmail().equals(email)) {
            throw new AccessDeniedException(
                    "You can only create offers for your own jobs");
        }

        if (application.getStatus() != ApplicationStatus.SELECTED) {
            throw new IllegalArgumentException(
                    "Only selected candidates can receive offers");
        }

        recruitment.requireNoActiveInterviews(applicationId);
        if (offerRepository.existsByApplication_Id(applicationId)) {
            throw new IllegalArgumentException(
                    "An offer already exists for this application");
        }

        if (offeredSalary == null ||
                offeredSalary.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Offered salary must be greater than zero");
        }

        if (joiningDate == null ||
                !joiningDate.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "Joining date must be in the future");
        }

        if (validUntil == null ||
                !validUntil.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "Offer validity date must be in the future");
        }

        if (!validUntil.isBefore(joiningDate)) {
            throw new IllegalArgumentException(
                    "Offer expiry date must be before joining date");
        }

        Offer offer = new Offer();
        offer.setApplication(application);
        offer.setOfferedSalary(offeredSalary);
        offer.setJoiningDate(joiningDate);
        offer.setValidUntil(validUntil);
        offer.setStatus(OfferStatus.OFFERED);

        Offer saved = offerRepository.save(offer);
        notifications.candidate(Type.OFFER_RELEASED, application);
        recruitment.audit(applicationId,"OFFER",saved.getId(),email,"RELEASED",null,"OFFERED");
        return saved;
    }

    // Get offer using application ID
    public Optional<Offer> getOfferByApplication(
            Long applicationId,
            String email,
            boolean isAdmin,
            boolean isRecruiter) {

        Application application = applicationRepository
                .findById(applicationId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Application not found"));

        if (!isAdmin) {
            boolean hasAccess;

            if (isRecruiter) {
                hasAccess = application.getJob()
                        .getRecruiter().getEmail().equals(email);
            } else {
                hasAccess = application.getCandidate()
                        .getUser().getEmail().equals(email);
            }

            if (!hasAccess) {
                throw new AccessDeniedException(
                        "You cannot view this offer");
            }
        }

        return offerRepository.findByApplication_Id(applicationId);
    }

    // Update offer status
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Offer updateOfferStatus(
            Long offerId,
            OfferStatus newStatus,
            String email,
            boolean isAdmin,
            boolean isRecruiter) {

        Long appId=offerRepository.findApplicationId(offerId).orElseThrow(()->new EntityNotFoundException("Offer not found"));
        applicationRepository.findForUpdate(appId).orElseThrow(()->new EntityNotFoundException("Application not found"));
        Offer offer = offerRepository.findForUpdate(offerId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Offer not found"));

        Application application = offer.getApplication();

        if (!isAdmin) {
            boolean hasAccess;

            if (isRecruiter) {
                hasAccess = application.getJob()
                        .getRecruiter().getEmail().equals(email);
            } else {
                hasAccess = application.getCandidate()
                        .getUser().getEmail().equals(email);
            }

            if (!hasAccess) {
                throw new AccessDeniedException(
                        "You cannot update this offer");
            }
        }

        if (newStatus == null) {
            throw new IllegalArgumentException(
                    "Offer status is required");
        }

        if (offer.getStatus() != OfferStatus.OFFERED) {
            throw new IllegalArgumentException(
                    "Only offered records can be updated");
        }

        if (isRecruiter || isAdmin) {
            if (newStatus != OfferStatus.WITHDRAWN &&
                    newStatus != OfferStatus.EXPIRED) {
                throw new AccessDeniedException(
                        "Recruiters can only withdraw or expire offers");
            }
        } else if (!isRecruiter && !isAdmin) {
            if (newStatus != OfferStatus.ACCEPTED &&
                    newStatus != OfferStatus.REJECTED) {
                throw new AccessDeniedException(
                        "Candidates can only accept or reject offers");
            }
        }

        if (newStatus == OfferStatus.OFFERED) {
            throw new IllegalArgumentException(
                    "Offer is already in offered status");
        }

        boolean expired = LocalDate.now().isAfter(offer.getValidUntil());
        if (expired && (newStatus == OfferStatus.ACCEPTED || newStatus == OfferStatus.REJECTED)) {
            throw new IllegalStateException("Offer validity has ended");
        }
        if (!expired && newStatus == OfferStatus.EXPIRED) {
            throw new IllegalArgumentException("Offer is still valid");
        }
        if(newStatus==OfferStatus.ACCEPTED) {
            if(application.getStatus()!=ApplicationStatus.SELECTED) throw new IllegalStateException("Application must still be selected");
            recruitment.requireNoActiveInterviews(appId);
            users.findForUpdate(application.getCandidate().getUser().getId()).orElseThrow();
            Long accepted=recruitment.jdbc().queryForObject("SELECT COUNT(*) FROM offers o JOIN applications a ON a.id=o.application_id WHERE a.candidate_id=? AND o.status='ACCEPTED' AND o.id<>?",Long.class,application.getCandidate().getId(),offerId);
            if(accepted!=null&&accepted>0) throw new IllegalStateException("Candidate has already accepted another offer");
        }
        offer.setStatus(newStatus);
        recruitment.audit(appId,"OFFER",offerId,email,"STATUS_CHANGED","OFFERED",newStatus.name());

        if (newStatus == OfferStatus.ACCEPTED) {
            application.setStatus(ApplicationStatus.HIRED);
            recruitment.audit(appId,"APPLICATION",appId,email,"OFFER_ACCEPTED","SELECTED","HIRED");
            recruitment.jdbc().update("UPDATE hn_booking_invite SET state='CLOSED' WHERE application_id=? AND state='OPEN'",appId);
            notifications.recruiter(Type.OFFER_ACCEPTED, application);
        } else if (newStatus == OfferStatus.EXPIRED) {
            notifications.candidate(Type.OFFER_EXPIRED, application);
        } else if (newStatus == OfferStatus.REJECTED) {
            notifications.recruiter(Type.OFFER_REJECTED, application);
        }

        return offerRepository.save(offer);
    }
}