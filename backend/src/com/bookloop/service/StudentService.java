package com.bookloop.service;

import com.bookloop.data.DataStore;
import com.bookloop.model.Student;
import com.bookloop.util.ValidationUtil;
import java.util.List;

// student register, duplicate email check wagera yaha hota h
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

    public Student updateStudentProfile(String studentId, String college, String department,
                                        int semester, String phone) {
        Student student = store.getStudent(studentId);
        if (student == null) {
            throw new IllegalArgumentException("Student not found: " + studentId);
        }
        ValidationUtil.validateCollege(college);
        ValidationUtil.validateDepartment(department);
        ValidationUtil.validateSemester(semester);
        ValidationUtil.validatePhone(phone);

        student.setCollege(college);
        student.setDepartment(department);
        student.setSemester(semester);
        student.setPhone(phone.trim());
        store.updateStudent(student);
        store.logActivity("Updated profile for student " + student.getName() + " (" + student.getId() + ")");
        return student;
    }
}
