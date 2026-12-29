package com.smarthrms.service;

import com.smarthrms.dto.UserRegistrationRequest;
import com.smarthrms.dto.UserResponse;
import com.smarthrms.entity.User;
import com.smarthrms.entity.Candidate;
import com.smarthrms.enums.Role;
import com.smarthrms.repository.UserRepository;
import com.smarthrms.repository.CandidateRepository;
import org.springframework.http.HttpStatus;
import com.smarthrms.dto.StaffRegistrationRequest;
import java.util.List;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final CandidateRepository candidateRepository;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            CandidateRepository candidateRepository) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.candidateRepository = candidateRepository;
    }

    @Transactional
    public UserResponse registerUser(UserRegistrationRequest request) {

        if (request.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new IllegalArgumentException("Password exceeds BCrypt byte limit");
        // Check whether email already exists
        if (userRepository.existsByEmail(request.email())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email is already registered"
            );
        }

        // Create user
        User user = new User();

        user.setName(request.name());
        user.setEmail(request.email());

        // Hash password before saving
        user.setPasswordHash(
                passwordEncoder.encode(request.password())
        );

        user.setRole(Role.CANDIDATE);

        // Save user
        User savedUser = userRepository.save(user);

        // Create candidate profile
        Candidate candidate = new Candidate();
        candidate.setUser(savedUser);

        // Save candidate profile
        candidateRepository.save(candidate);

        // Return safe response
        return new UserResponse(
                savedUser.getId(),
                savedUser.getName(),
                savedUser.getEmail(),
                savedUser.getRole()
        );
    }

    private UserResponse response(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole());
    }
    @Transactional(readOnly = true)
    public UserResponse currentUser(String email) {
        return response(userRepository.findByEmail(email).orElseThrow(() -> new EntityNotFoundException("User not found")));
    }
    @Transactional(readOnly = true)
    public List<UserResponse> listUsers() {
        return userRepository.findAll().stream().map(this::response).toList();
    }
    @Transactional(readOnly = true)
    public UserResponse getUser(Long id) {
        return response(userRepository.findById(id).orElseThrow(() -> new EntityNotFoundException("User not found")));
    }
    @Transactional(readOnly = true)
    public List<UserResponse> listInterviewers() {
        return userRepository.findByRoleOrderByNameAsc(Role.INTERVIEWER).stream().map(this::response).toList();
    }
    @Transactional
    public UserResponse createStaff(StaffRegistrationRequest request) {
        if (request.role() != Role.RECRUITER && request.role() != Role.INTERVIEWER)
            throw new IllegalArgumentException("Only recruiter and interviewer accounts can be created here");
        if (userRepository.existsByEmail(request.email()))
            throw new IllegalStateException("Email is already registered");
        if (request.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new IllegalArgumentException("Password exceeds BCrypt byte limit");
        User user = new User();
        user.setName(request.name());
        user.setEmail(request.email());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(request.role());
        return response(userRepository.save(user));
    }
}
