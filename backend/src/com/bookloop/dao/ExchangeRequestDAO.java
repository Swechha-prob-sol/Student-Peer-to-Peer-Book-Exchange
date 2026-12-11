package com.bookloop.dao;

import com.bookloop.db.DBConnection;
import com.bookloop.model.Book;
import com.bookloop.model.ExchangeRequest;
import com.bookloop.model.RequestStatus;
import com.bookloop.model.Student;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/**
 * Direct JDBC DAO for the {@code exchange_requests} table, including explicit
 * multi-table transactions for accepting, cancelling, and completing exchanges/sales.
 */
public class ExchangeRequestDAO {

    private static final String SELECT_COLUMNS =
            "id, book_id, book_title, book_price, seller_id, seller_name, "
            + "requester_id, requester_name, request_type, offered_book_id, "
            + "offered_book_title, request_date, status, tracking_step, notes";

    public boolean insert(ExchangeRequest request) throws SQLException {
        String sql = "INSERT INTO exchange_requests (" + SELECT_COLUMNS + ") "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            bindRequestParameters(stmt, request);
            return stmt.executeUpdate() > 0;
        }
    }

    public ExchangeRequest findById(String id) throws SQLException {
        if (id == null) return null;
        String sql = "SELECT " + SELECT_COLUMNS + " FROM exchange_requests WHERE id = ?";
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

    public List<ExchangeRequest> findAll() throws SQLException {
        List<ExchangeRequest> requests = new ArrayList<>();
        String sql = "SELECT " + SELECT_COLUMNS + " FROM exchange_requests ORDER BY request_date DESC, id ASC";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                requests.add(mapRow(rs));
            }
        }
        return requests;
    }

    public boolean update(ExchangeRequest request) throws SQLException {
        String sql = "UPDATE exchange_requests SET book_id = ?, book_title = ?, book_price = ?, "
                + "seller_id = ?, seller_name = ?, requester_id = ?, requester_name = ?, "
                + "request_type = ?, offered_book_id = ?, offered_book_title = ?, request_date = ?, "
                + "status = ?, tracking_step = ?, notes = ? WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, request.getBookId());
            stmt.setString(2, request.getBookTitle());
            stmt.setDouble(3, request.getBookPrice());
            stmt.setString(4, request.getSellerId());
            stmt.setString(5, request.getSellerName());
            stmt.setString(6, request.getRequesterId());
            stmt.setString(7, request.getRequesterName());
            stmt.setString(8, request.getRequestType());
            if (request.getOfferedBookId() != null && !request.getOfferedBookId().trim().isEmpty()) {
                stmt.setString(9, request.getOfferedBookId().trim());
            } else {
                stmt.setNull(9, Types.VARCHAR);
            }
            stmt.setString(10, request.getOfferedBookTitle());
            stmt.setString(11, request.getRequestDate());
            stmt.setString(12, request.getStatus().name());
            stmt.setInt(13, request.getTrackingStep());
            stmt.setString(14, request.getNotes());
            stmt.setString(15, request.getId());
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean delete(String id) throws SQLException {
        if (id == null) return false;
        String sql = "DELETE FROM exchange_requests WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, id.trim());
            return stmt.executeUpdate() > 0;
        }
    }

    public int deleteClosedByStudent(String studentId) throws SQLException {
        if (studentId == null) return 0;
        String sql = "DELETE FROM exchange_requests "
                + "WHERE (LOWER(seller_id) = LOWER(?) OR LOWER(requester_id) = LOWER(?)) "
                + "AND status IN ('REJECTED', 'CANCELLED')";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, studentId.trim());
            stmt.setString(2, studentId.trim());
            return stmt.executeUpdate();
        }
    }

    /**
     * Explicit JDBC transaction for accepting a request and reserving the target book
     * ({@code status = 'Pending'}) atomically.
     */
    public boolean acceptRequestTransaction(ExchangeRequest request, Book targetBook) throws SQLException {
        return updateRequestAndBookStatusTransaction(request, targetBook);
    }

    /**
     * Explicit JDBC transaction for cancelling a request and restoring an accepted book
     * back to {@code 'Active'} atomically if applicable.
     */
    public boolean cancelRequestTransaction(ExchangeRequest request, Book bookToReactivate) throws SQLException {
        return updateRequestAndBookStatusTransaction(request, bookToReactivate);
    }

    /**
     * Explicit JDBC transaction for completing an exchange or purchase:
     * atomically updates the request status/step, target book status ({@code Sold} or {@code Exchanged}),
     * offered book status (for 1-to-1 exchanges), and seller/requester completion counters.
     */
    public boolean completeExchangeTransaction(ExchangeRequest request, Book targetBook, Book offeredBook,
                                               Student seller, Student requester) throws SQLException {
        try (Connection conn = DBConnection.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement reqStmt = conn.prepareStatement(
                        "UPDATE exchange_requests SET status = ?, tracking_step = ? WHERE id = ?")) {
                    reqStmt.setString(1, request.getStatus().name());
                    reqStmt.setInt(2, request.getTrackingStep());
                    reqStmt.setString(3, request.getId());
                    reqStmt.executeUpdate();
                }

                if (targetBook != null) {
                    try (PreparedStatement bookStmt = conn.prepareStatement(
                            "UPDATE books SET status = ? WHERE id = ?")) {
                        bookStmt.setString(1, targetBook.getStatus());
                        bookStmt.setString(2, targetBook.getId());
                        bookStmt.executeUpdate();
                    }
                }

                if (offeredBook != null) {
                    try (PreparedStatement offeredStmt = conn.prepareStatement(
                            "UPDATE books SET status = ? WHERE id = ?")) {
                        offeredStmt.setString(1, offeredBook.getStatus());
                        offeredStmt.setString(2, offeredBook.getId());
                        offeredStmt.executeUpdate();
                    }
                }

                if (seller != null) {
                    try (PreparedStatement sellerStmt = conn.prepareStatement(
                            "UPDATE students SET books_sold = ?, books_exchanged = ? WHERE id = ?")) {
                        sellerStmt.setInt(1, seller.getBooksSold());
                        sellerStmt.setInt(2, seller.getBooksExchanged());
                        sellerStmt.setString(3, seller.getId());
                        sellerStmt.executeUpdate();
                    }
                }

                if (requester != null) {
                    try (PreparedStatement requesterStmt = conn.prepareStatement(
                            "UPDATE students SET books_exchanged = ? WHERE id = ?")) {
                        requesterStmt.setInt(1, requester.getBooksExchanged());
                        requesterStmt.setString(2, requester.getId());
                        requesterStmt.executeUpdate();
                    }
                }

                conn.commit();
                return true;
            } catch (SQLException e) {
                try {
                    conn.rollback();
                } catch (SQLException suppressed) {
                    e.addSuppressed(suppressed);
                }
                throw e;
            } finally {
                try {
                    conn.setAutoCommit(originalAutoCommit);
                } catch (SQLException ignored) {
                    // Best-effort restore before closing.
                }
            }
        }
    }

    private boolean updateRequestAndBookStatusTransaction(ExchangeRequest request, Book book) throws SQLException {
        try (Connection conn = DBConnection.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement reqStmt = conn.prepareStatement(
                        "UPDATE exchange_requests SET status = ?, tracking_step = ? WHERE id = ?")) {
                    reqStmt.setString(1, request.getStatus().name());
                    reqStmt.setInt(2, request.getTrackingStep());
                    reqStmt.setString(3, request.getId());
                    reqStmt.executeUpdate();
                }

                if (book != null) {
                    try (PreparedStatement bookStmt = conn.prepareStatement(
                            "UPDATE books SET status = ? WHERE id = ?")) {
                        bookStmt.setString(1, book.getStatus());
                        bookStmt.setString(2, book.getId());
                        bookStmt.executeUpdate();
                    }
                }

                conn.commit();
                return true;
            } catch (SQLException e) {
                try {
                    conn.rollback();
                } catch (SQLException suppressed) {
                    e.addSuppressed(suppressed);
                }
                throw e;
            } finally {
                try {
                    conn.setAutoCommit(originalAutoCommit);
                } catch (SQLException ignored) {
                    // Best-effort restore before closing.
                }
            }
        }
    }

    private void bindRequestParameters(PreparedStatement stmt, ExchangeRequest request) throws SQLException {
        stmt.setString(1, request.getId());
        stmt.setString(2, request.getBookId());
        stmt.setString(3, request.getBookTitle());
        stmt.setDouble(4, request.getBookPrice());
        stmt.setString(5, request.getSellerId());
        stmt.setString(6, request.getSellerName());
        stmt.setString(7, request.getRequesterId());
        stmt.setString(8, request.getRequesterName());
        stmt.setString(9, request.getRequestType());
        if (request.getOfferedBookId() != null && !request.getOfferedBookId().trim().isEmpty()) {
            stmt.setString(10, request.getOfferedBookId().trim());
        } else {
            stmt.setNull(10, Types.VARCHAR);
        }
        stmt.setString(11, request.getOfferedBookTitle());
        stmt.setString(12, request.getRequestDate());
        stmt.setString(13, request.getStatus().name());
        stmt.setInt(14, request.getTrackingStep());
        stmt.setString(15, request.getNotes());
    }

    private ExchangeRequest mapRow(ResultSet rs) throws SQLException {
        String offeredId = rs.getString("offered_book_id");
        if (offeredId != null && offeredId.trim().isEmpty()) {
            offeredId = null;
        }
        return new ExchangeRequest(
                rs.getString("id"),
                rs.getString("book_id"),
                rs.getString("book_title"),
                rs.getDouble("book_price"),
                rs.getString("seller_id"),
                rs.getString("seller_name"),
                rs.getString("requester_id"),
                rs.getString("requester_name"),
                rs.getString("request_type"),
                offeredId,
                rs.getString("offered_book_title"),
                rs.getString("request_date"),
                RequestStatus.fromString(rs.getString("status")),
                rs.getInt("tracking_step"),
                rs.getString("notes")
        );
    }
}
