package com.bookloop.dao;

import com.bookloop.db.DBConnection;
import com.bookloop.model.Rating;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Direct JDBC DAO for the {@code ratings} table.
 */
public class RatingDAO {

    private static final String SELECT_COLUMNS =
            "id, seller_id, reviewer_id, reviewer_name, rating, comment, review_date";

    public boolean insert(Rating rating) throws SQLException {
        String sql = "INSERT INTO ratings (" + SELECT_COLUMNS + ") VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, rating.getId());
            stmt.setString(2, rating.getSellerId());
            stmt.setString(3, rating.getReviewerId());
            stmt.setString(4, rating.getReviewerName());
            stmt.setDouble(5, rating.getRating());
            stmt.setString(6, rating.getComment());
            stmt.setString(7, rating.getDate());
            return stmt.executeUpdate() > 0;
        }
    }

    public Rating findById(String id) throws SQLException {
        if (id == null) return null;
        String sql = "SELECT " + SELECT_COLUMNS + " FROM ratings WHERE id = ?";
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

    public List<Rating> findBySellerId(String sellerId) throws SQLException {
        List<Rating> ratings = new ArrayList<>();
        if (sellerId == null) return ratings;
        String sql = "SELECT " + SELECT_COLUMNS + " FROM ratings WHERE seller_id = ? ORDER BY review_date DESC, id ASC";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, sellerId.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    ratings.add(mapRow(rs));
                }
            }
        }
        return ratings;
    }

    public List<Rating> findAll() throws SQLException {
        List<Rating> ratings = new ArrayList<>();
        String sql = "SELECT " + SELECT_COLUMNS + " FROM ratings ORDER BY id ASC";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                ratings.add(mapRow(rs));
            }
        }
        return ratings;
    }

    public boolean update(Rating rating) throws SQLException {
        String sql = "UPDATE ratings SET seller_id = ?, reviewer_id = ?, reviewer_name = ?, "
                + "rating = ?, comment = ?, review_date = ? WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, rating.getSellerId());
            stmt.setString(2, rating.getReviewerId());
            stmt.setString(3, rating.getReviewerName());
            stmt.setDouble(4, rating.getRating());
            stmt.setString(5, rating.getComment());
            stmt.setString(6, rating.getDate());
            stmt.setString(7, rating.getId());
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean delete(String id) throws SQLException {
        if (id == null) return false;
        String sql = "DELETE FROM ratings WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, id.trim());
            return stmt.executeUpdate() > 0;
        }
    }

    private Rating mapRow(ResultSet rs) throws SQLException {
        return new Rating(
                rs.getString("id"),
                rs.getString("seller_id"),
                rs.getString("reviewer_id"),
                rs.getString("reviewer_name"),
                rs.getDouble("rating"),
                rs.getString("comment"),
                rs.getString("review_date")
        );
    }
}
