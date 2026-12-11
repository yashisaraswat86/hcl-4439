package com.example.studentcrud.controller;

import com.example.studentcrud.entity.Student;
import com.example.studentcrud.service.StudentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.http.HttpResponse;
import java.util.List;

@RestController
@RequestMapping("/api/student")
public class StudentController {
    @Autowired
    StudentService studentService ;

    @GetMapping("/get/{id}")
    public ResponseEntity<Student> get(@PathVariable Long id){
        Student student = studentService.get(id);
        return ResponseEntity.ok(student) ;
    }

    @GetMapping("/getall")
    public ResponseEntity<List<Student>> get(){
        List<Student> students = studentService.getall();
        return ResponseEntity.ok(students) ;
    }

    @PostMapping("/create")
    public ResponseEntity<Student> create(@RequestBody Student student){
        Student student1 = studentService.create(student);
        return ResponseEntity.ok(student1);
    }


    @PutMapping("/update/{id}")
    public ResponseEntity<Student> update(@PathVariable Long id ,@RequestBody Student student){
        Student student1 = studentService.update(id , student);
        return ResponseEntity.ok(student1);
    }

    @DeleteMapping("/delete/{id}")
    public ResponseEntity<String> delete(@PathVariable Long id){
        String text = studentService.delete(id) ;
        return ResponseEntity.ok(text) ;
    }
}
