package com.bookloop.service;

import com.bookloop.comparator.BookAuthorComparator;
import com.bookloop.comparator.BookPriceAscendingComparator;
import com.bookloop.comparator.BookPriceDescendingComparator;
import com.bookloop.comparator.BookTitleComparator;
import com.bookloop.data.DataStore;
import com.bookloop.model.Book;
import com.bookloop.model.Condition;
import com.bookloop.model.ListingType;
import com.bookloop.model.Student;
import com.bookloop.util.ValidationUtil;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// handles book catalog ops - add, search, sort, update, delete
public class BookService {
    private final DataStore store;
    private static int nextBookIdNum = 225;

    public BookService(DataStore store) {
        this.store = store;
    }

    public Book addBook(String title, String author, String isbn, String subject,
                        String category, int semester, String edition, Condition condition,
                        double price, ListingType listingType, String preferredExchange,
                        String description, Student seller) {
        if (seller == null) {
            throw new IllegalArgumentException("Seller must be a valid registered student.");
        }
        ValidationUtil.validateBook(title, author, isbn, subject, semester, price, listingType);

        while (store.getBook("BK" + nextBookIdNum) != null) {
            nextBookIdNum++;
        }
        String bookId = "BK" + (nextBookIdNum++);
        String dateListed = LocalDate.now().toString();

        Book book = new Book(
                bookId, title, author, isbn, subject, category, semester, edition,
                condition, price, listingType, preferredExchange, description,
                seller.getId(), seller.getName(), seller.getCollege(), seller.getRating(),
                "Active", dateListed
        );

        store.addBook(book);
        return book;
    }

    public Book getBookById(String id) {
        return store.getBook(id);
    }

    public List<Book> getAllBooks() {
        return store.getAllBooks();
    }

    public List<Book> getAvailableBooks() {
        return store.getActiveBooks();
    }

    // free text search across title author subject etc
    public List<Book> searchBooks(String keyword) {
        store.recordSearchKeyword(keyword);
        List<Book> results = new ArrayList<>();
        if (keyword == null || keyword.trim().isEmpty()) {
            return getAvailableBooks();
        }
        for (Book b : store.getAllBooks()) {
            if (b.matchesKeyword(keyword)) {
                results.add(b);
            }
        }
        return results;
    }

    // subject aur semester dono match karke search krta h
    public List<Book> searchBooks(String subject, int semester) {
        List<Book> results = new ArrayList<>();
        for (Book b : store.getAllBooks()) {
            if (b.matchesSubject(subject) && b.matchesSemester(semester)) {
                results.add(b);
            }
        }
        return results;
    }

    // sirf semester wise filter
    public List<Book> searchBooksBySemester(int semester) {
        List<Book> results = new ArrayList<>();
        for (Book b : store.getAllBooks()) {
            if (b.matchesSemester(semester)) {
                results.add(b);
            }
        }
        return results;
    }

    // filter by auther name
    public List<Book> searchBooksByAuthor(String author) {
        List<Book> results = new ArrayList<>();
        if (author == null) return results;
        String query = author.toLowerCase().trim();
        for (Book b : store.getAllBooks()) {
            if (b.getAuthor().toLowerCase().contains(query)) {
                results.add(b);
            }
        }
        return results;
    }

    // filter by subject name
    public List<Book> searchBooksBySubject(String subject) {
        List<Book> results = new ArrayList<>();
        if (subject == null) return results;
        for (Book b : store.getAllBooks()) {
            if (b.matchesSubject(subject)) {
                results.add(b);
            }
        }
        return results;
    }

    // default sort using Book.compareTo (A-Z)
    public List<Book> sortBooksNaturally(List<Book> list) {
        List<Book> sorted = new ArrayList<>(list);
        Collections.sort(sorted);
        return sorted;
    }

    // title wise sort krta h BookTitleComparator se
    public List<Book> sortByTitle(List<Book> list) {
        List<Book> sorted = new ArrayList<>(list);
        sorted.sort(new BookTitleComparator());
        return sorted;
    }

    // sorts by author name alphabetically
    public List<Book> sortByAuthor(List<Book> list) {
        List<Book> sorted = new ArrayList<>(list);
        sorted.sort(new BookAuthorComparator());
        return sorted;
    }

    // sasta se mehenga sort (low to high)
    public List<Book> sortByPriceLowToHigh(List<Book> list) {
        List<Book> sorted = new ArrayList<>(list);
        sorted.sort(new BookPriceAscendingComparator());
        return sorted;
    }

    // high to low price sort
    public List<Book> sortByPriceHighToLow(List<Book> list) {
        List<Book> sorted = new ArrayList<>(list);
        sorted.sort(new BookPriceDescendingComparator());
        return sorted;
    }

    public boolean updateBookDetails(String bookId, String newTitle, String newAuthor,
                                     double newPrice, Condition newCondition,
                                     ListingType newType, String newStatus) {
        Book book = store.getBook(bookId);
        if (book == null) return false;

        if (newTitle != null && !newTitle.trim().isEmpty()) book.setTitle(newTitle);
        if (newAuthor != null && !newAuthor.trim().isEmpty()) book.setAuthor(newAuthor);
        if (newPrice >= 0) book.setPrice(newPrice);
        if (newCondition != null) book.setCondition(newCondition);
        if (newType != null) book.setListingType(newType);
        if (newStatus != null && !newStatus.trim().isEmpty()) book.setStatus(newStatus);

        return store.updateBook(book);
    }

    public boolean deleteBook(String bookId, String studentId) {
        Book book = store.getBook(bookId);
        if (book == null) return false;
        // check krlo apni hi book delete kr rha h na
        if (!book.getSellerId().equalsIgnoreCase(studentId)) {
            throw new SecurityException("Unauthorized: You can only delete books that you listed.");
        }
        return store.deleteBook(bookId);
    }

    public List<Book> getBooksBySeller(String sellerId) {
        List<Book> sellerBooks = new ArrayList<>();
        for (Book b : store.getAllBooks()) {
            if (b.getSellerId().equalsIgnoreCase(sellerId)) {
                sellerBooks.add(b);
            }
        }
        return sellerBooks;
    }
}
