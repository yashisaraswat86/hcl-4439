package com.smarthrms.service;

import com.smarthrms.entity.Candidate;
import com.smarthrms.repository.CandidateRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;


import com.smarthrms.dto.CandidateResponse;
import org.springframework.security.access.AccessDeniedException;
import java.util.Objects;

import java.util.Optional;

@Service
public class CandidateService {

    private final CandidateRepository candidateRepository;
    private final ResumeStorageService resumeStorageService;

    public CandidateService(
            CandidateRepository candidateRepository,
            ResumeStorageService resumeStorageService) {

        this.candidateRepository = candidateRepository;
        this.resumeStorageService = resumeStorageService;
    }

    public Optional<Candidate> getCandidateById(Long id) {
        return candidateRepository.findById(id);
    }

    @Transactional
    public String uploadResume(String email, MultipartFile file) {

        Candidate candidate = candidateRepository
                .findByUser_Email(email)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Candidate not found"));

        String oldFilename = candidate.getResumePath();

        String newFilename = resumeStorageService.storeResume(file);

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public void afterCompletion(int status) {

                        if (status == STATUS_COMMITTED) {

                            resumeStorageService.deleteResume(oldFilename);

                        } else if (status == STATUS_ROLLED_BACK) {

                            resumeStorageService.deleteResume(newFilename);
                        }
                    }
                }
        );

        candidate.setResumePath(newFilename);

        candidateRepository.save(candidate);

        return newFilename;
    }

    public Resource downloadResume(String email) {

        Candidate candidate = candidateRepository
                .findByUser_Email(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Candidate not found"
                ));

        return resumeStorageService.loadResume(
                candidate.getResumePath()
        );
    }

    @Transactional
    public void deleteResume(String email) {

        Candidate candidate = candidateRepository
                .findByUser_Email(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Candidate not found"
                ));

        String filename = candidate.getResumePath();

        if (filename == null || filename.isBlank()) {
            return;
        }

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public void afterCommit() {

                        resumeStorageService.deleteResume(filename);
                    }
                }
        );

        candidate.setResumePath(null);

        candidateRepository.save(candidate);
    }

    @Transactional
    public CandidateResponse updateMyProfile(String email, String phone, String skills) {
        Candidate candidate = candidateRepository.findByUser_Email(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Candidate not found"));
        candidate.setPhone(phone == null ? null : phone.trim());
        candidate.setSkills(skills == null ? null : skills.trim());
        candidateRepository.save(candidate);
        return getMyProfile(email);
    }

    @Transactional(readOnly = true)
    public CandidateResponse getMyProfile(String email) {
        Candidate candidate = candidateRepository.findByUser_Email(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Candidate not found"));
        return new CandidateResponse(
                candidate.getId(),
                candidate.getUser().getName(),
                candidate.getUser().getEmail(),
                candidate.getPhone(),
                candidate.getSkills(),
                candidate.getResumePath() != null &&
                        !candidate.getResumePath().isBlank()
        );
    }

    @Transactional(readOnly = true)
    public CandidateResponse getCandidateProfile(
            Long id, String email, boolean isAdmin) {

        Candidate candidate = candidateRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Candidate not found"
                ));

        if (!isAdmin &&
                !Objects.equals(
                        candidate.getUser().getEmail(), email)) {

            throw new AccessDeniedException(
                    "You are not authorized to access this profile"
            );
        }

        return new CandidateResponse(
                candidate.getId(),
                candidate.getUser().getName(),
                candidate.getUser().getEmail(),
                candidate.getPhone(),
                candidate.getSkills(),
                candidate.getResumePath() != null &&
                        !candidate.getResumePath().isBlank()
        );
    }
}
