package com.bookloop.dao;

import com.bookloop.db.DBConnection;
import com.bookloop.model.Book;
import com.bookloop.model.Condition;
import com.bookloop.model.ListingType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Direct JDBC DAO for the {@code books} table.
 */
public class BookDAO {

    private static final String SELECT_COLUMNS =
            "id, seller_id, title, author, isbn, subject, category, semester, edition, "
            + "book_condition, price, listing_type, preferred_exchange, description, "
            + "seller_name, seller_college, seller_rating, status, date_listed";

    public boolean insert(Book book) throws SQLException {
        String sql = "INSERT INTO books (" + SELECT_COLUMNS + ") "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, book.getId());
            stmt.setString(2, book.getSellerId());
            stmt.setString(3, book.getTitle());
            stmt.setString(4, book.getAuthor());
            stmt.setString(5, book.getIsbn());
            stmt.setString(6, book.getSubject());
            stmt.setString(7, book.getCategory());
            stmt.setInt(8, book.getSemester());
            stmt.setString(9, book.getEdition());
            stmt.setString(10, book.getCondition().name());
            stmt.setDouble(11, book.getPrice());
            stmt.setString(12, book.getListingType().name());
            stmt.setString(13, book.getPreferredExchange());
            stmt.setString(14, book.getDescription());
            stmt.setString(15, book.getSellerName());
            stmt.setString(16, book.getSellerCollege());
            stmt.setDouble(17, book.getSellerRating());
            stmt.setString(18, book.getStatus());
            stmt.setString(19, book.getDateListed());
            return stmt.executeUpdate() > 0;
        }
    }

    public Book findById(String id) throws SQLException {
        if (id == null) return null;
        String sql = "SELECT " + SELECT_COLUMNS + " FROM books WHERE id = ?";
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

    public List<Book> findAll() throws SQLException {
        List<Book> books = new ArrayList<>();
        String sql = "SELECT " + SELECT_COLUMNS + " FROM books ORDER BY id ASC";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                books.add(mapRow(rs));
            }
        }
        return books;
    }

    public List<Book> findBySellerId(String sellerId) throws SQLException {
        List<Book> books = new ArrayList<>();
        if (sellerId == null) return books;
        String sql = "SELECT " + SELECT_COLUMNS + " FROM books WHERE seller_id = ? ORDER BY id ASC";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, sellerId.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    books.add(mapRow(rs));
                }
            }
        }
        return books;
    }

    public boolean update(Book book) throws SQLException {
        String sql = "UPDATE books SET seller_id = ?, title = ?, author = ?, isbn = ?, "
                + "subject = ?, category = ?, semester = ?, edition = ?, book_condition = ?, "
                + "price = ?, listing_type = ?, preferred_exchange = ?, description = ?, "
                + "seller_name = ?, seller_college = ?, seller_rating = ?, status = ?, "
                + "date_listed = ? WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, book.getSellerId());
            stmt.setString(2, book.getTitle());
            stmt.setString(3, book.getAuthor());
            stmt.setString(4, book.getIsbn());
            stmt.setString(5, book.getSubject());
            stmt.setString(6, book.getCategory());
            stmt.setInt(7, book.getSemester());
            stmt.setString(8, book.getEdition());
            stmt.setString(9, book.getCondition().name());
            stmt.setDouble(10, book.getPrice());
            stmt.setString(11, book.getListingType().name());
            stmt.setString(12, book.getPreferredExchange());
            stmt.setString(13, book.getDescription());
            stmt.setString(14, book.getSellerName());
            stmt.setString(15, book.getSellerCollege());
            stmt.setDouble(16, book.getSellerRating());
            stmt.setString(17, book.getStatus());
            stmt.setString(18, book.getDateListed());
            stmt.setString(19, book.getId());
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean updateStatus(String id, String status) throws SQLException {
        if (id == null) return false;
        String sql = "UPDATE books SET status = ? WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, status);
            stmt.setString(2, id.trim());
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean delete(String id) throws SQLException {
        if (id == null) return false;
        String sql = "DELETE FROM books WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, id.trim());
            return stmt.executeUpdate() > 0;
        }
    }

    private Book mapRow(ResultSet rs) throws SQLException {
        return new Book(
                rs.getString("id"),
                rs.getString("title"),
                rs.getString("author"),
                rs.getString("isbn"),
                rs.getString("subject"),
                rs.getString("category"),
                rs.getInt("semester"),
                rs.getString("edition"),
                Condition.fromString(rs.getString("book_condition")),
                rs.getDouble("price"),
                ListingType.fromString(rs.getString("listing_type")),
                rs.getString("preferred_exchange"),
                rs.getString("description"),
                rs.getString("seller_id"),
                rs.getString("seller_name"),
                rs.getString("seller_college"),
                rs.getDouble("seller_rating"),
                rs.getString("status"),
                rs.getString("date_listed")
        );
    }
}
