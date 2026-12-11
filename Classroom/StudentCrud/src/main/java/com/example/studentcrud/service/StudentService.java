package com.example.studentcrud.service;

import com.example.studentcrud.entity.Department;
import com.example.studentcrud.entity.Student;
import com.example.studentcrud.repository.DepartmentRepository;
import com.example.studentcrud.repository.StudentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class StudentService {
    @Autowired
    StudentRepository studentRepository ;
    DepartmentRepository departmentRepository;
    //create student
    public Student create(Student student){
        return studentRepository.save(student) ;
    }


    //get student
    public Student get(Long id){
        Student student =  studentRepository.findById(id).orElse(null) ;
        return student ;
    }

    //get all students
    public List<Student> getall(){
        return studentRepository.findAll();
    }

    //update student
    public Student update(Long id  , Student student){
        Student updatedStudent = studentRepository.findById(id).orElse(null) ;
        if(updatedStudent != null){
            updatedStudent.setName(student.getName());
            updatedStudent.setAge(student.getAge());
            updatedStudent.setDepartment(student.getDepartment());
            updatedStudent.setEmail(student.getEmail());
            studentRepository.save(updatedStudent);
        }

        return updatedStudent ;
    }

    //delete student
    public String delete(Long id){
        studentRepository.deleteById(id);
        return "Student Deleted" ;
    }
}
