package com.bookloop.service;

import com.bookloop.data.DataStore;
import com.bookloop.model.Student;
import com.bookloop.util.StringUtils;
import com.bookloop.util.ValidationUtil;
import java.util.Collection;
import java.util.List;

// student register, duplicate email check wagera yaha hota h
public class StudentService {
    public static final int DEFAULT_NEXT_ID = 110;
    private final DataStore store;
    private static int nextStudentIdNum = DEFAULT_NEXT_ID;

    public StudentService(DataStore store) {
        this.store = store;
    }

    public static synchronized int getNextStudentIdNum() {
        return nextStudentIdNum;
    }

    public static synchronized void setNextStudentIdNum(int nextId) {
        nextStudentIdNum = Math.max(DEFAULT_NEXT_ID, nextId);
    }

    public static synchronized void resetIdCounter() {
        nextStudentIdNum = DEFAULT_NEXT_ID;
    }

    public static synchronized void syncIdCounter(Collection<Student> students) {
        int maxNum = DEFAULT_NEXT_ID - 1;
        if (students != null) {
            for (Student s : students) {
                if (s != null) {
                    maxNum = Math.max(maxNum, StringUtils.extractNumericSuffix(s.getId(), "STU", maxNum));
                }
            }
        }
        nextStudentIdNum = Math.max(nextStudentIdNum, maxNum + 1);
    }

    private static synchronized String allocateNextStudentId(DataStore store) {
        while (store.getStudent("STU" + nextStudentIdNum) != null) {
            nextStudentIdNum++;
        }
        return "STU" + (nextStudentIdNum++);
    }

    public Student registerStudent(String name, String email, String phone,
                                   String college, String department, int semester) {
        ValidationUtil.validateStudent(name, email, phone, college, department, semester);

        synchronized (store) {
            if (store.isEmailRegistered(email)) {
                throw new IllegalArgumentException("A student is already registered with this email: " + email);
            }

            String studentId = allocateNextStudentId(store);
            String today = java.time.LocalDate.now().toString();

            Student student = new Student(studentId, name, email, phone, today, college, department, semester);
            boolean success = store.addStudent(student);
            return success ? student : null;
        }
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
