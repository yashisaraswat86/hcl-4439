package org.example.basicmockito;

import org.example.basicmockito.entity.Student;
import org.example.basicmockito.service.StudentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class BasicMockitoApplicationTests {

    @InjectMocks
    private StudentService studentService;

    @Test
    public void testAddStudent() {
        Student student = new Student(
                1L, "John", "Doe", "joe@gmail.com");

        Student student1 = new Student(
                2L, "Diya", "Doe", "diya@gmail.com");

        Student saved = studentService.save(student);
        Student saved1 = studentService.save(student1);

        assertEquals(student, saved);
        assertEquals(student1, saved1);

        assertEquals(student, studentService.existsById(1L).get());
        assertEquals(student1, studentService.existsById(2L).get());
    }

    @Test
    public void testExistsById() {
        Student student = new Student(
                1L, "John", "Doe", "joe@gmail.com");

        studentService.save(student);

        assertTrue(studentService.existsById(1L).isPresent());
        assertFalse(studentService.existsById(2L).isPresent());
    }

    @Test
    public void testExistsByEmail() {
        Student student = new Student(
                1L, "John", "Doe", "joe@gmail.com");

        studentService.save(student);

        assertTrue(studentService.existsByEmail("joe@gmail.com").isPresent());
        assertFalse(studentService.existsByEmail("abc@gmail.com").isPresent());
    }

    @Test
    public void testDeleteById() {
        Student student = new Student(
                1L, "John", "Doe", "joe@gmail.com");

        studentService.save(student);

        String result = studentService.deleteById(1L);

        assertEquals("Student deleted successfully", result);
        assertTrue(studentService.existsById(1L).isEmpty());
    }

    @Test
    public void testDeleteNonExistingStudent() {
        String result = studentService.deleteById(10L);

        assertEquals("Student not found", result);
    }
}