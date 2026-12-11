package com.bookloop.dao;

import com.bookloop.db.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * Direct JDBC DAO for the {@code wishlist} join table.
 */
public class WishlistDAO {

    public boolean insert(String studentId, String bookId) throws SQLException {
        if (studentId == null || bookId == null) return false;
        String sql = "INSERT IGNORE INTO wishlist (student_id, book_id) VALUES (?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, studentId.trim());
            stmt.setString(2, bookId.trim());
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean exists(String studentId, String bookId) throws SQLException {
        if (studentId == null || bookId == null) return false;
        String sql = "SELECT 1 FROM wishlist WHERE student_id = ? AND book_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, studentId.trim());
            stmt.setString(2, bookId.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    public List<String> findByStudentId(String studentId) throws SQLException {
        List<String> bookIds = new ArrayList<>();
        if (studentId == null) return bookIds;
        String sql = "SELECT book_id FROM wishlist WHERE student_id = ? ORDER BY added_at ASC, book_id ASC";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, studentId.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    bookIds.add(rs.getString("book_id"));
                }
            }
        }
        return bookIds;
    }

    public Map<String, LinkedHashSet<String>> findAll() throws SQLException {
        Map<String, LinkedHashSet<String>> wishlists = new HashMap<>();
        String sql = "SELECT student_id, book_id FROM wishlist ORDER BY added_at ASC, book_id ASC";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                String studentId = rs.getString("student_id");
                String bookId = rs.getString("book_id");
                wishlists.computeIfAbsent(studentId, k -> new LinkedHashSet<>()).add(bookId);
            }
        }
        return wishlists;
    }

    public boolean delete(String studentId, String bookId) throws SQLException {
        if (studentId == null || bookId == null) return false;
        String sql = "DELETE FROM wishlist WHERE student_id = ? AND book_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, studentId.trim());
            stmt.setString(2, bookId.trim());
            return stmt.executeUpdate() > 0;
        }
    }
}
