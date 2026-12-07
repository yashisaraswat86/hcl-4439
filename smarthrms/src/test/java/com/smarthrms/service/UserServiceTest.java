package com.smarthrms.service;
import com.smarthrms.dto.*;
import com.smarthrms.entity.User;
import com.smarthrms.enums.Role;
import com.smarthrms.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class UserServiceTest {
    private final UserRepository users = mock(UserRepository.class);
    private final CandidateRepository candidates = mock(CandidateRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final UserService service = new UserService(users, encoder, candidates);
    @Test void staffCreationHashesPasswordAndDoesNotCreateCandidate() {
        when(encoder.encode("Example123!")).thenReturn("hashed");
        when(users.save(any(User.class))).thenAnswer(i -> i.getArgument(0));
        var result = service.createStaff(new StaffRegistrationRequest("Recruiter", "r@example.com", "Example123!", Role.RECRUITER));
        assertEquals(Role.RECRUITER, result.role());
        verify(users).save(argThat(u -> "hashed".equals(u.getPasswordHash())));
        verifyNoInteractions(candidates);
    }
    @Test void cannotCreateAdminThroughStaffApi() {
        assertThrows(IllegalArgumentException.class, () -> service.createStaff(new StaffRegistrationRequest("Admin", "a@example.com", "Example123!", Role.ADMIN)));
        verifyNoInteractions(users, candidates, encoder);
    }
    @Test void duplicateStaffEmailRejected() {
        when(users.existsByEmail("r@example.com")).thenReturn(true);
        assertThrows(IllegalStateException.class, () -> service.createStaff(new StaffRegistrationRequest("Recruiter", "r@example.com", "Example123!", Role.RECRUITER)));
        verify(users, never()).save(any());
    }
}

