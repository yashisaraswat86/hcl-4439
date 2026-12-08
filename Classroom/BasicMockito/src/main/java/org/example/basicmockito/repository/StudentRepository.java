package org.example.basicmockito.repository;

import org.example.basicmockito.entity.Student;
import org.springframework.stereotype.Repository;

import java.util.Optional;

public interface StudentRepository {

    Student save(Student student);

    Optional<Student> existsById(Long id);

    Optional<Student> existsByEmail(String email);

    String deleteById(Long id);
}
