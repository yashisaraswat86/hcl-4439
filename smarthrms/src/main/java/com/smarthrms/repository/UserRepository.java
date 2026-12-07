package com.smarthrms.repository;

import com.smarthrms.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.List;
import com.smarthrms.enums.Role;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    List<User> findByRoleOrderByNameAsc(Role role);

    boolean existsByEmail(String email);
}
