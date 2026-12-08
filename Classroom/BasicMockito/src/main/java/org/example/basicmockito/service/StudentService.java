package org.example.basicmockito.service;

import org.example.basicmockito.entity.Student;
import org.example.basicmockito.repository.StudentRepository;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
public class StudentService implements StudentRepository {

    private final Map<Long, Student> map = new HashMap<>();

    @Override
    public Student save(Student student) {
        map.put(student.getId(), student);
        return student;
    }

    @Override
    public Optional<Student> existsById(Long id) {
        return Optional.ofNullable(map.get(id));
    }

    @Override
    public Optional<Student> existsByEmail(String email) {

        for (Student student : map.values()) {
            if (student.getEmail().equals(email)) {
                return Optional.of(student);
            }
        }

        return Optional.empty();
    }

    @Override
    public String deleteById(Long id) {

        if (map.containsKey(id)) {
            map.remove(id);
            return "Student deleted successfully";
        }

        return "Student not found";
    }
}