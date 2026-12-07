package com.smarthrms.controller;
import com.smarthrms.dto.*;
import com.smarthrms.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {
    private final UserService service;
    public AdminUserController(UserService service) { this.service = service; }
    @GetMapping public List<UserResponse> list() { return service.listUsers(); }
    @GetMapping("/{id}") public UserResponse get(@PathVariable Long id) { return service.getUser(id); }
    @PostMapping public ResponseEntity<UserResponse> create(@Valid @RequestBody StaffRegistrationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createStaff(request));
    }
}
