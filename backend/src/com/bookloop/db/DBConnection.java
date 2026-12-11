package com.bookloop.db;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

/**
 * Barebones JDBC connection manager for BookLoop MySQL persistence.
 * Loads configuration from {@code backend/db.properties} with safe defaults,
 * probes MySQL availability quietly, and initializes schema tables on demand.
 */
public final class DBConnection {

    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/bookloop?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private static final String DEFAULT_USER = "root";
    private static final String DEFAULT_PASSWORD = "";
    private static final String[] PROPERTY_LOCATIONS = {
            "backend/db.properties",
            "db.properties"
    };

    private static String dbUrl = DEFAULT_URL;
    private static String dbUser = DEFAULT_USER;
    private static String dbPassword = DEFAULT_PASSWORD;
    private static boolean configLoaded = false;

    private static volatile boolean probed = false;
    private static volatile boolean available = false;
    private static volatile String lastError = "";

    private DBConnection() {
        throw new UnsupportedOperationException("DBConnection is a utility class.");
    }

    /**
     * Loads {@code backend/db.properties} if not already loaded.
     */
    private static synchronized void ensureConfigLoaded() {
        if (configLoaded) {
            return;
        }
        reloadConfig();
    }

    /**
     * Reloads JDBC URL, user, and password from {@code backend/db.properties},
     * falling back to sensible local MySQL defaults if the file is absent.
     */
    public static synchronized void reloadConfig() {
        dbUrl = DEFAULT_URL;
        dbUser = DEFAULT_USER;
        dbPassword = DEFAULT_PASSWORD;

        for (String path : PROPERTY_LOCATIONS) {
            File file = new File(path);
            if (file.isFile()) {
                Properties props = new Properties();
                try (FileInputStream fis = new FileInputStream(file)) {
                    props.load(fis);
                    String url = props.getProperty("db.url");
                    String user = props.getProperty("db.user");
                    String pass = props.getProperty("db.password");
                    if (url != null && !url.trim().isEmpty()) {
                        dbUrl = url.trim();
                    }
                    if (user != null && !user.trim().isEmpty()) {
                        dbUser = user.trim();
                    }
                    if (pass != null) {
                        dbPassword = pass;
                    }
                } catch (IOException ignored) {
                    // Fall back quietly to defaults if properties file cannot be read.
                }
                break;
            }
        }
        configLoaded = true;
    }

    /**
     * Opens a new JDBC {@link Connection} via {@link DriverManager#getConnection(String, String, String)}.
     *
     * @return an open MySQL JDBC connection
     * @throws SQLException if MySQL is unreachable or credentials fail
     */
    public static Connection getConnection() throws SQLException {
        ensureConfigLoaded();
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException ignored) {
            // DriverManager auto-discovery handles JDBC 4+ drivers if present on classpath.
        }
        return DriverManager.getConnection(dbUrl, dbUser, dbPassword);
    }

    /**
     * Quietly checks whether local MySQL is reachable and caches the result.
     * Never prints noisy stack traces when MySQL is offline.
     *
     * @return {@code true} if a connection to MySQL succeeds; {@code false} otherwise
     */
    public static synchronized boolean isAvailable() {
        if (!probed) {
            return refreshAvailability();
        }
        return available;
    }

    /**
     * Re-probes MySQL connectivity quietly and updates the cached availability flag.
     *
     * @return {@code true} if MySQL is currently reachable; {@code false} otherwise
     */
    public static synchronized boolean refreshAvailability() {
        ensureConfigLoaded();
        int previousTimeout = DriverManager.getLoginTimeout();
        DriverManager.setLoginTimeout(2);
        try (Connection conn = getConnection()) {
            available = (conn != null && !conn.isClosed() && conn.isValid(2));
            lastError = available ? "" : "Database connection validation failed.";
        } catch (SQLException | LinkageError | RuntimeException e) {
            available = false;
            lastError = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
        } finally {
            DriverManager.setLoginTimeout(previousTimeout);
            probed = true;
        }
        return available;
    }

    /**
     * Returns the cached connectivity status without triggering a fresh probe.
     */
    public static boolean isConnected() {
        return available;
    }

    /**
     * Marks MySQL unavailable (e.g., if a runtime query fails due to lost server connection).
     */
    public static synchronized void markUnavailable(String reason) {
        available = false;
        probed = true;
        if (reason != null && !reason.trim().isEmpty()) {
            lastError = reason.trim();
        }
    }

    public static String getDbUrl() {
        ensureConfigLoaded();
        return dbUrl;
    }

    public static String getDbUser() {
        ensureConfigLoaded();
        return dbUser;
    }

    public static String getLastError() {
        return lastError;
    }

    /**
     * Runs {@code CREATE TABLE IF NOT EXISTS} DDL statements for all 6 BookLoop tables
     * using {@link Statement#execute(String)}.
     *
     * @throws SQLException if schema creation fails
     */
    public static void initializeSchema() throws SQLException {
        String createStudents = "CREATE TABLE IF NOT EXISTS students ("
                + "id VARCHAR(32) NOT NULL, "
                + "name VARCHAR(100) NOT NULL, "
                + "email VARCHAR(150) NOT NULL, "
                + "phone VARCHAR(30) NOT NULL, "
                + "joined_date VARCHAR(20) NOT NULL, "
                + "college VARCHAR(150) NOT NULL, "
                + "department VARCHAR(150) NOT NULL, "
                + "semester INT NOT NULL, "
                + "rating DOUBLE NOT NULL DEFAULT 5.0, "
                + "review_count INT NOT NULL DEFAULT 0, "
                + "books_sold INT NOT NULL DEFAULT 0, "
                + "books_exchanged INT NOT NULL DEFAULT 0, "
                + "PRIMARY KEY (id), "
                + "UNIQUE KEY uk_students_email (email)"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci";

        String createBooks = "CREATE TABLE IF NOT EXISTS books ("
                + "id VARCHAR(32) NOT NULL, "
                + "seller_id VARCHAR(32) NOT NULL, "
                + "title VARCHAR(200) NOT NULL, "
                + "author VARCHAR(200) NOT NULL, "
                + "isbn VARCHAR(40) NOT NULL, "
                + "subject VARCHAR(150) NOT NULL, "
                + "category VARCHAR(100) NOT NULL, "
                + "semester INT NOT NULL, "
                + "edition VARCHAR(100) NOT NULL, "
                + "book_condition VARCHAR(30) NOT NULL, "
                + "price DOUBLE NOT NULL DEFAULT 0.0, "
                + "listing_type VARCHAR(30) NOT NULL, "
                + "preferred_exchange TEXT, "
                + "description TEXT, "
                + "seller_name VARCHAR(100) NOT NULL, "
                + "seller_college VARCHAR(150) NOT NULL, "
                + "seller_rating DOUBLE NOT NULL DEFAULT 5.0, "
                + "status VARCHAR(30) NOT NULL DEFAULT 'Active', "
                + "date_listed VARCHAR(20) NOT NULL, "
                + "PRIMARY KEY (id), "
                + "KEY idx_books_seller (seller_id), "
                + "KEY idx_books_subject (subject), "
                + "KEY idx_books_status (status), "
                + "CONSTRAINT fk_books_seller FOREIGN KEY (seller_id) "
                + "REFERENCES students (id) ON DELETE CASCADE ON UPDATE CASCADE"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci";

        String createExchangeRequests = "CREATE TABLE IF NOT EXISTS exchange_requests ("
                + "id VARCHAR(32) NOT NULL, "
                + "book_id VARCHAR(32) NOT NULL, "
                + "book_title VARCHAR(200) NOT NULL, "
                + "book_price DOUBLE NOT NULL DEFAULT 0.0, "
                + "seller_id VARCHAR(32) NOT NULL, "
                + "seller_name VARCHAR(100) NOT NULL, "
                + "requester_id VARCHAR(32) NOT NULL, "
                + "requester_name VARCHAR(100) NOT NULL, "
                + "request_type VARCHAR(30) NOT NULL, "
                + "offered_book_id VARCHAR(32) NULL, "
                + "offered_book_title VARCHAR(200), "
                + "request_date VARCHAR(20) NOT NULL, "
                + "status VARCHAR(30) NOT NULL, "
                + "tracking_step INT NOT NULL DEFAULT 1, "
                + "notes TEXT, "
                + "PRIMARY KEY (id), "
                + "KEY idx_requests_book (book_id), "
                + "KEY idx_requests_seller (seller_id), "
                + "KEY idx_requests_requester (requester_id), "
                + "CONSTRAINT fk_requests_book FOREIGN KEY (book_id) "
                + "REFERENCES books (id) ON DELETE CASCADE ON UPDATE CASCADE, "
                + "CONSTRAINT fk_requests_seller FOREIGN KEY (seller_id) "
                + "REFERENCES students (id) ON DELETE CASCADE ON UPDATE CASCADE, "
                + "CONSTRAINT fk_requests_requester FOREIGN KEY (requester_id) "
                + "REFERENCES students (id) ON DELETE CASCADE ON UPDATE CASCADE, "
                + "CONSTRAINT fk_requests_offered_book FOREIGN KEY (offered_book_id) "
                + "REFERENCES books (id) ON DELETE SET NULL ON UPDATE CASCADE"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci";

        String createRatings = "CREATE TABLE IF NOT EXISTS ratings ("
                + "id VARCHAR(32) NOT NULL, "
                + "seller_id VARCHAR(32) NOT NULL, "
                + "reviewer_id VARCHAR(32) NOT NULL, "
                + "reviewer_name VARCHAR(100) NOT NULL, "
                + "rating DOUBLE NOT NULL, "
                + "comment TEXT, "
                + "review_date VARCHAR(20) NOT NULL, "
                + "PRIMARY KEY (id), "
                + "KEY idx_ratings_seller (seller_id), "
                + "KEY idx_ratings_reviewer (reviewer_id), "
                + "CONSTRAINT fk_ratings_seller FOREIGN KEY (seller_id) "
                + "REFERENCES students (id) ON DELETE CASCADE ON UPDATE CASCADE, "
                + "CONSTRAINT fk_ratings_reviewer FOREIGN KEY (reviewer_id) "
                + "REFERENCES students (id) ON DELETE CASCADE ON UPDATE CASCADE"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci";

        String createWishlist = "CREATE TABLE IF NOT EXISTS wishlist ("
                + "student_id VARCHAR(32) NOT NULL, "
                + "book_id VARCHAR(32) NOT NULL, "
                + "added_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                + "PRIMARY KEY (student_id, book_id), "
                + "KEY idx_wishlist_book (book_id), "
                + "CONSTRAINT fk_wishlist_student FOREIGN KEY (student_id) "
                + "REFERENCES students (id) ON DELETE CASCADE ON UPDATE CASCADE, "
                + "CONSTRAINT fk_wishlist_book FOREIGN KEY (book_id) "
                + "REFERENCES books (id) ON DELETE CASCADE ON UPDATE CASCADE"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci";

        String createMessages = "CREATE TABLE IF NOT EXISTS messages ("
                + "id VARCHAR(32) NOT NULL, "
                + "sender_id VARCHAR(32) NOT NULL, "
                + "receiver_id VARCHAR(32) NOT NULL, "
                + "book_id VARCHAR(32) NULL, "
                + "text TEXT NOT NULL, "
                + "sent_at VARCHAR(32) NOT NULL, "
                + "is_read BOOLEAN NOT NULL DEFAULT FALSE, "
                + "PRIMARY KEY (id), "
                + "KEY idx_messages_sender (sender_id), "
                + "KEY idx_messages_receiver (receiver_id), "
                + "KEY idx_messages_book (book_id), "
                + "CONSTRAINT fk_messages_sender FOREIGN KEY (sender_id) "
                + "REFERENCES students (id) ON DELETE CASCADE ON UPDATE CASCADE, "
                + "CONSTRAINT fk_messages_receiver FOREIGN KEY (receiver_id) "
                + "REFERENCES students (id) ON DELETE CASCADE ON UPDATE CASCADE"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci";

        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(createStudents);
            stmt.execute(createBooks);
            stmt.execute(createExchangeRequests);
            stmt.execute(createRatings);
            stmt.execute(createWishlist);
            stmt.execute(createMessages);
        }
    }

    /**
     * Clears all rows from the 6 application tables in foreign-key-safe order
     * inside a single transaction.
     *
     * @throws SQLException if database deletion fails
     */
    public static void clearAllTables() throws SQLException {
        String[] deleteStatements = {
                "DELETE FROM messages",
                "DELETE FROM wishlist",
                "DELETE FROM ratings",
                "DELETE FROM exchange_requests",
                "DELETE FROM books",
                "DELETE FROM students"
        };

        try (Connection conn = getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try (Statement stmt = conn.createStatement()) {
                for (String sql : deleteStatements) {
                    stmt.executeUpdate(sql);
                }
                conn.commit();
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
}
