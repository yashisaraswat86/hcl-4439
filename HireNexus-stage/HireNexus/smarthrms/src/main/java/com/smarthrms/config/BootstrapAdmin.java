package com.smarthrms.config;
import com.smarthrms.entity.User;
import com.smarthrms.enums.Role;
import com.smarthrms.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class BootstrapAdmin {
    @Bean
    ApplicationRunner createInitialAdmin(UserRepository users, PasswordEncoder passwords,
            @Value("${BOOTSTRAP_ADMIN_EMAIL:}") String email,
            @Value("${BOOTSTRAP_ADMIN_PASSWORD:}") String password) {
        return args -> {
            if (email.isBlank() && password.isBlank()) return;
            if (!email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+") ||
                email.length() > 150 || password.length() < 16 ||
                password.getBytes(StandardCharsets.UTF_8).length > 72)
                throw new IllegalStateException("Invalid initial admin credentials");
            if (!users.findByRoleOrderByNameAsc(Role.ADMIN).isEmpty()) return;
            if (users.existsByEmail(email)) throw new IllegalStateException("Initial admin email already in use");
            var admin = new User();
            admin.setName("HireNexus Administrator");
            admin.setEmail(email);
            admin.setPasswordHash(passwords.encode(password));
            admin.setRole(Role.ADMIN);
            users.save(admin);
        };
    }
}
