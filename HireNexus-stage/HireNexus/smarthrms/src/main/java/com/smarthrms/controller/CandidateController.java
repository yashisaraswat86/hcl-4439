package com.smarthrms.controller;

import com.smarthrms.dto.CandidateResponse;
import com.smarthrms.dto.CandidateProfileUpdateRequest;
import jakarta.validation.Valid;
import com.smarthrms.service.CandidateService;
import org.springframework.http.ResponseEntity;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;

import java.util.Map;

@RestController
@RequestMapping("/api/candidates")
public class CandidateController {

    private final CandidateService candidateService;

    public CandidateController(CandidateService candidateService) {
        this.candidateService = candidateService;
    }

    @PreAuthorize("hasRole('CANDIDATE')")
    @PutMapping("/me")
    public ResponseEntity<CandidateResponse> updateMyProfile(
            @Valid @RequestBody CandidateProfileUpdateRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(candidateService.updateMyProfile(
                authentication.getName(), request.phone(), request.skills()));
    }

    @PreAuthorize("hasRole('CANDIDATE')")
    @GetMapping("/me")
    public ResponseEntity<CandidateResponse> getMyProfile(
            Authentication authentication) {
        return ResponseEntity.ok(
                candidateService.getMyProfile(authentication.getName())
        );
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'CANDIDATE')")
    @GetMapping("/{id}")
    public ResponseEntity<CandidateResponse> getCandidate(
            @PathVariable Long id,
            Authentication authentication) {

        String email = authentication.getName();

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_ADMIN"));

        CandidateResponse response =
                candidateService.getCandidateProfile(
                        id, email, isAdmin
                );

        return ResponseEntity.ok(response);
    }

    @PreAuthorize("hasRole('CANDIDATE')")
    @PostMapping(
            value = "/resume",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<Map<String, String>> uploadResume(
            @RequestParam("file") MultipartFile file,
            Authentication authentication) {

        String email = authentication.getName();

        String filename = candidateService.uploadResume(email, file);

        return ResponseEntity.ok(Map.of(
                "message", "Resume uploaded successfully",
                "filename", filename
        ));
    }

    @PreAuthorize("hasRole('CANDIDATE')")
    @GetMapping("/resume")
    public ResponseEntity<Resource> downloadResume(
            Authentication authentication) {

        String email = authentication.getName();

        Resource resource = candidateService.downloadResume(email);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"resume.pdf\""
                )
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(resource);
    }

    @PreAuthorize("hasRole('CANDIDATE')")
    @DeleteMapping("/resume")
    public ResponseEntity<Void> deleteResume(
            Authentication authentication) {

        String email = authentication.getName();

        candidateService.deleteResume(email);

        return ResponseEntity.noContent().build();
    }
}