package com.bookloop.service;

import com.bookloop.data.DataStore;
import com.bookloop.model.Student;
import com.bookloop.util.ValidationUtil;
import java.util.List;

/**
 * Handles student registration, duplicate-email checks, and profile lookups.
 */
public class StudentService {
    private final DataStore store;
    private static int nextStudentIdNum = 110;

    public StudentService(DataStore store) {
        this.store = store;
    }

    public Student registerStudent(String name, String email, String phone,
                                   String college, String department, int semester) {
        ValidationUtil.validateStudent(name, email, phone, college, department, semester);

        if (store.isEmailRegistered(email)) {
            throw new IllegalArgumentException("A student is already registered with this email: " + email);
        }

        while (store.getStudent("STU" + nextStudentIdNum) != null) {
            nextStudentIdNum++;
        }
        String studentId = "STU" + (nextStudentIdNum++);
        String today = java.time.LocalDate.now().toString();

        Student student = new Student(studentId, name, email, phone, today, college, department, semester);
        boolean success = store.addStudent(student);
        return success ? student : null;
    }

    public Student getStudentById(String id) {
        return store.getStudent(id);
    }

    public Student getStudentByEmail(String email) {
        return store.getStudentByEmail(email);
    }

    public List<Student> getAllStudents() {
        return store.getAllStudents();
    }
}
