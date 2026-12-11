package com.bookloop.dao;

import com.bookloop.db.DBConnection;
import com.bookloop.model.Student;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Direct JDBC DAO for the {@code students} table.
 */
public class StudentDAO {

    private static final String SELECT_COLUMNS =
            "id, name, email, phone, joined_date, college, department, semester, "
            + "rating, review_count, books_sold, books_exchanged";

    public boolean insert(Student student) throws SQLException {
        String sql = "INSERT INTO students (" + SELECT_COLUMNS + ") "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, student.getId());
            stmt.setString(2, student.getName());
            stmt.setString(3, student.getEmail());
            stmt.setString(4, student.getPhone());
            stmt.setString(5, student.getJoinedDate());
            stmt.setString(6, student.getCollege());
            stmt.setString(7, student.getDepartment());
            stmt.setInt(8, student.getSemester());
            stmt.setDouble(9, student.getRating());
            stmt.setInt(10, student.getReviewCount());
            stmt.setInt(11, student.getBooksSold());
            stmt.setInt(12, student.getBooksExchanged());
            return stmt.executeUpdate() > 0;
        }
    }

    public Student findById(String id) throws SQLException {
        if (id == null) return null;
        String sql = "SELECT " + SELECT_COLUMNS + " FROM students WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, id.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }
        return null;
    }

    public Student findByEmail(String email) throws SQLException {
        if (email == null) return null;
        String sql = "SELECT " + SELECT_COLUMNS + " FROM students WHERE LOWER(email) = LOWER(?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, email.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }
        return null;
    }

    public List<Student> findAll() throws SQLException {
        List<Student> students = new ArrayList<>();
        String sql = "SELECT " + SELECT_COLUMNS + " FROM students ORDER BY id ASC";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                students.add(mapRow(rs));
            }
        }
        return students;
    }

    public boolean update(Student student) throws SQLException {
        String sql = "UPDATE students SET name = ?, email = ?, phone = ?, joined_date = ?, "
                + "college = ?, department = ?, semester = ?, rating = ?, review_count = ?, "
                + "books_sold = ?, books_exchanged = ? WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, student.getName());
            stmt.setString(2, student.getEmail());
            stmt.setString(3, student.getPhone());
            stmt.setString(4, student.getJoinedDate());
            stmt.setString(5, student.getCollege());
            stmt.setString(6, student.getDepartment());
            stmt.setInt(7, student.getSemester());
            stmt.setDouble(8, student.getRating());
            stmt.setInt(9, student.getReviewCount());
            stmt.setInt(10, student.getBooksSold());
            stmt.setInt(11, student.getBooksExchanged());
            stmt.setString(12, student.getId());
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean delete(String id) throws SQLException {
        if (id == null) return false;
        String sql = "DELETE FROM students WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, id.trim());
            return stmt.executeUpdate() > 0;
        }
    }

    public int count() throws SQLException {
        String sql = "SELECT COUNT(*) FROM students";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        }
        return 0;
    }

    private Student mapRow(ResultSet rs) throws SQLException {
        return new Student(
                rs.getString("id"),
                rs.getString("name"),
                rs.getString("email"),
                rs.getString("phone"),
                rs.getString("joined_date"),
                rs.getString("college"),
                rs.getString("department"),
                rs.getInt("semester"),
                rs.getDouble("rating"),
                rs.getInt("review_count"),
                rs.getInt("books_sold"),
                rs.getInt("books_exchanged")
        );
    }
}
