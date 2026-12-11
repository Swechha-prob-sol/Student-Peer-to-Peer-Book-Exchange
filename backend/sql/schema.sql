-- BookLoop MySQL Schema (Task 2: Barebones JDBC Persistence Layer)
-- Matches the 6 core entities: students, books, exchange_requests, ratings, wishlist, messages

CREATE DATABASE IF NOT EXISTS bookloop
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE bookloop;

-- 1. Students table (matches com.bookloop.model.Student / User)
CREATE TABLE IF NOT EXISTS students (
    id              VARCHAR(32)  NOT NULL,
    name            VARCHAR(100) NOT NULL,
    email           VARCHAR(150) NOT NULL,
    phone           VARCHAR(30)  NOT NULL,
    joined_date     VARCHAR(20)  NOT NULL,
    college         VARCHAR(150) NOT NULL,
    department      VARCHAR(150) NOT NULL,
    semester        INT          NOT NULL,
    rating          DOUBLE       NOT NULL DEFAULT 5.0,
    review_count    INT          NOT NULL DEFAULT 0,
    books_sold      INT          NOT NULL DEFAULT 0,
    books_exchanged INT          NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_students_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Books table (matches com.bookloop.model.Book / Item)
CREATE TABLE IF NOT EXISTS books (
    id                 VARCHAR(32)  NOT NULL,
    seller_id          VARCHAR(32)  NOT NULL,
    title              VARCHAR(200) NOT NULL,
    author             VARCHAR(200) NOT NULL,
    isbn               VARCHAR(40)  NOT NULL,
    subject            VARCHAR(150) NOT NULL,
    category           VARCHAR(100) NOT NULL,
    semester           INT          NOT NULL,
    edition            VARCHAR(100) NOT NULL,
    book_condition     VARCHAR(30)  NOT NULL,
    price              DOUBLE       NOT NULL DEFAULT 0.0,
    listing_type       VARCHAR(30)  NOT NULL,
    preferred_exchange TEXT,
    description        TEXT,
    seller_name        VARCHAR(100) NOT NULL,
    seller_college     VARCHAR(150) NOT NULL,
    seller_rating      DOUBLE       NOT NULL DEFAULT 5.0,
    status             VARCHAR(30)  NOT NULL DEFAULT 'Active',
    date_listed        VARCHAR(20)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_books_seller (seller_id),
    KEY idx_books_subject (subject),
    KEY idx_books_status (status),
    CONSTRAINT fk_books_seller
        FOREIGN KEY (seller_id) REFERENCES students (id)
        ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Exchange & Purchase Requests table (matches com.bookloop.model.ExchangeRequest / Request)
CREATE TABLE IF NOT EXISTS exchange_requests (
    id                 VARCHAR(32)  NOT NULL,
    book_id            VARCHAR(32)  NOT NULL,
    book_title         VARCHAR(200) NOT NULL,
    book_price         DOUBLE       NOT NULL DEFAULT 0.0,
    seller_id          VARCHAR(32)  NOT NULL,
    seller_name        VARCHAR(100) NOT NULL,
    requester_id       VARCHAR(32)  NOT NULL,
    requester_name     VARCHAR(100) NOT NULL,
    request_type       VARCHAR(30)  NOT NULL,
    offered_book_id    VARCHAR(32)  NULL,
    offered_book_title VARCHAR(200),
    request_date       VARCHAR(20)  NOT NULL,
    status             VARCHAR(30)  NOT NULL,
    tracking_step      INT          NOT NULL DEFAULT 1,
    notes              TEXT,
    PRIMARY KEY (id),
    KEY idx_requests_book (book_id),
    KEY idx_requests_seller (seller_id),
    KEY idx_requests_requester (requester_id),
    CONSTRAINT fk_requests_book
        FOREIGN KEY (book_id) REFERENCES books (id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_requests_seller
        FOREIGN KEY (seller_id) REFERENCES students (id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_requests_requester
        FOREIGN KEY (requester_id) REFERENCES students (id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_requests_offered_book
        FOREIGN KEY (offered_book_id) REFERENCES books (id)
        ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Ratings & Reviews table (matches com.bookloop.model.Rating)
CREATE TABLE IF NOT EXISTS ratings (
    id            VARCHAR(32)  NOT NULL,
    seller_id     VARCHAR(32)  NOT NULL,
    reviewer_id   VARCHAR(32)  NOT NULL,
    reviewer_name VARCHAR(100) NOT NULL,
    rating        DOUBLE       NOT NULL,
    comment       TEXT,
    review_date   VARCHAR(20)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_ratings_seller (seller_id),
    KEY idx_ratings_reviewer (reviewer_id),
    CONSTRAINT fk_ratings_seller
        FOREIGN KEY (seller_id) REFERENCES students (id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_ratings_reviewer
        FOREIGN KEY (reviewer_id) REFERENCES students (id)
        ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. Wishlist table (composite primary key student_id + book_id)
CREATE TABLE IF NOT EXISTS wishlist (
    student_id VARCHAR(32) NOT NULL,
    book_id    VARCHAR(32) NOT NULL,
    added_at   TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (student_id, book_id),
    KEY idx_wishlist_book (book_id),
    CONSTRAINT fk_wishlist_student
        FOREIGN KEY (student_id) REFERENCES students (id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_wishlist_book
        FOREIGN KEY (book_id) REFERENCES books (id)
        ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. Messages table (matches com.bookloop.model.Message)
CREATE TABLE IF NOT EXISTS messages (
    id          VARCHAR(32) NOT NULL,
    sender_id   VARCHAR(32) NOT NULL,
    receiver_id VARCHAR(32) NOT NULL,
    book_id     VARCHAR(32) NULL,
    text        TEXT        NOT NULL,
    sent_at     VARCHAR(32) NOT NULL,
    is_read     BOOLEAN     NOT NULL DEFAULT FALSE,
    PRIMARY KEY (id),
    KEY idx_messages_sender (sender_id),
    KEY idx_messages_receiver (receiver_id),
    KEY idx_messages_book (book_id),
    CONSTRAINT fk_messages_sender
        FOREIGN KEY (sender_id) REFERENCES students (id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_messages_receiver
        FOREIGN KEY (receiver_id) REFERENCES students (id)
        ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
