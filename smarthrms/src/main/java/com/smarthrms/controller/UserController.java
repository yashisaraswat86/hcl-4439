package com.smarthrms.controller;

import com.smarthrms.dto.UserRegistrationRequest;
import com.smarthrms.dto.UserResponse;
import com.smarthrms.service.UserService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponse> registerUser(
            @Valid @RequestBody UserRegistrationRequest request) {

        UserResponse response = userService.registerUser(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @GetMapping("/me")
    public UserResponse me(Authentication authentication) {
        return userService.currentUser(authentication.getName());
    }
    @GetMapping("/interviewers")
    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    public List<UserResponse> interviewers() { return userService.listInterviewers(); }
}
