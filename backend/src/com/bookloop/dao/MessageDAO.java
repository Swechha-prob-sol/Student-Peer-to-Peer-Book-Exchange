package com.bookloop.dao;

import com.bookloop.db.DBConnection;
import com.bookloop.model.Message;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/**
 * Direct JDBC DAO for the {@code messages} table.
 */
public class MessageDAO {

    private static final String SELECT_COLUMNS =
            "id, sender_id, receiver_id, book_id, text, sent_at, is_read";

    public boolean insert(Message message) throws SQLException {
        String sql = "INSERT INTO messages (" + SELECT_COLUMNS + ") VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, message.getId());
            stmt.setString(2, message.getSenderId());
            stmt.setString(3, message.getReceiverId());
            if (message.getBookId() != null && !message.getBookId().trim().isEmpty()) {
                stmt.setString(4, message.getBookId().trim());
            } else {
                stmt.setNull(4, Types.VARCHAR);
            }
            stmt.setString(5, message.getText());
            stmt.setString(6, message.getTimestamp());
            stmt.setBoolean(7, message.isRead());
            return stmt.executeUpdate() > 0;
        }
    }

    public Message findById(String id) throws SQLException {
        if (id == null) return null;
        String sql = "SELECT " + SELECT_COLUMNS + " FROM messages WHERE id = ?";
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

    public List<Message> findAll() throws SQLException {
        List<Message> messages = new ArrayList<>();
        String sql = "SELECT " + SELECT_COLUMNS + " FROM messages ORDER BY sent_at ASC, id ASC";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                messages.add(mapRow(rs));
            }
        }
        return messages;
    }

    public List<Message> findConversation(String studentA, String studentB) throws SQLException {
        List<Message> messages = new ArrayList<>();
        if (studentA == null || studentB == null) return messages;
        String sql = "SELECT " + SELECT_COLUMNS + " FROM messages "
                + "WHERE (LOWER(sender_id) = LOWER(?) AND LOWER(receiver_id) = LOWER(?)) "
                + "OR (LOWER(sender_id) = LOWER(?) AND LOWER(receiver_id) = LOWER(?)) "
                + "ORDER BY sent_at ASC, id ASC";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, studentA.trim());
            stmt.setString(2, studentB.trim());
            stmt.setString(3, studentB.trim());
            stmt.setString(4, studentA.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    messages.add(mapRow(rs));
                }
            }
        }
        return messages;
    }

    public boolean update(Message message) throws SQLException {
        String sql = "UPDATE messages SET sender_id = ?, receiver_id = ?, book_id = ?, "
                + "text = ?, sent_at = ?, is_read = ? WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, message.getSenderId());
            stmt.setString(2, message.getReceiverId());
            if (message.getBookId() != null && !message.getBookId().trim().isEmpty()) {
                stmt.setString(3, message.getBookId().trim());
            } else {
                stmt.setNull(3, Types.VARCHAR);
            }
            stmt.setString(4, message.getText());
            stmt.setString(5, message.getTimestamp());
            stmt.setBoolean(6, message.isRead());
            stmt.setString(7, message.getId());
            return stmt.executeUpdate() > 0;
        }
    }

    public int markConversationRead(String readerId, String otherStudentId) throws SQLException {
        if (readerId == null || otherStudentId == null) return 0;
        String sql = "UPDATE messages SET is_read = TRUE "
                + "WHERE LOWER(receiver_id) = LOWER(?) AND LOWER(sender_id) = LOWER(?) AND is_read = FALSE";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, readerId.trim());
            stmt.setString(2, otherStudentId.trim());
            return stmt.executeUpdate();
        }
    }

    public boolean delete(String id) throws SQLException {
        if (id == null) return false;
        String sql = "DELETE FROM messages WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, id.trim());
            return stmt.executeUpdate() > 0;
        }
    }

    private Message mapRow(ResultSet rs) throws SQLException {
        String bookId = rs.getString("book_id");
        return new Message(
                rs.getString("id"),
                rs.getString("sender_id"),
                rs.getString("receiver_id"),
                bookId != null ? bookId : "",
                rs.getString("text"),
                rs.getString("sent_at"),
                rs.getBoolean("is_read")
        );
    }
}
