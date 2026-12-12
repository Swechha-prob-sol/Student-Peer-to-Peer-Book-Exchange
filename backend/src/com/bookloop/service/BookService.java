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
import com.bookloop.util.StringUtils;
import com.bookloop.util.ValidationUtil;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.Set;

// book catalog ke saare operations handle karta hai - add, search, sort, update, undo, paging aur delete
public class BookService {
    private static class BookSnapshot {
        final String title;
        final String author;
        final double price;
        final Condition condition;
        final ListingType listingType;
        final String status;

        BookSnapshot(Book book) {
            this.title = book.getTitle();
            this.author = book.getAuthor();
            this.price = book.getPrice();
            this.condition = book.getCondition();
            this.listingType = book.getListingType();
            this.status = book.getStatus();
        }
    }

    public static final int DEFAULT_NEXT_ID = 225;

    private final DataStore store;
    private final Map<String, LinkedList<BookSnapshot>> editHistoryByBook = new HashMap<>();
    private static int nextBookIdNum = DEFAULT_NEXT_ID;

    public BookService(DataStore store) {
        this.store = store;
    }

    public static synchronized int getNextBookIdNum() {
        return nextBookIdNum;
    }

    public static synchronized void setNextBookIdNum(int nextId) {
        nextBookIdNum = Math.max(DEFAULT_NEXT_ID, nextId);
    }

    public static synchronized void resetIdCounter() {
        nextBookIdNum = DEFAULT_NEXT_ID;
    }

    public static synchronized void syncIdCounter(Collection<Book> books) {
        int maxNum = DEFAULT_NEXT_ID - 1;
        if (books != null) {
            for (Book b : books) {
                if (b != null) {
                    maxNum = Math.max(maxNum, StringUtils.extractNumericSuffix(b.getId(), "BK", maxNum));
                }
            }
        }
        nextBookIdNum = Math.max(nextBookIdNum, maxNum + 1);
    }

    public static synchronized String allocateNextBookId(DataStore store) {
        while (store.getBook("BK" + nextBookIdNum) != null) {
            nextBookIdNum++;
        }
        return "BK" + (nextBookIdNum++);
    }

    public Book addBook(String title, String author, String isbn, String subject,
                        String category, int semester, String edition, Condition condition,
                        double price, ListingType listingType, String preferredExchange,
                        String description, Student seller) {
        if (seller == null) {
            throw new IllegalArgumentException("Seller must be a valid registered student.");
        }
        ValidationUtil.validateBook(title, author, isbn, subject, semester, price, listingType);

        Book book;
        Set<String> watchers;
        synchronized (store) {
            String bookId = allocateNextBookId(store);
            String dateListed = LocalDate.now().toString();

            book = new Book(
                    bookId, title, author, isbn, subject, category, semester, edition,
                    condition, price, listingType, preferredExchange, description,
                    seller.getId(), seller.getName(), seller.getCollege(), seller.getRating(),
                    "Active", dateListed
            );

            store.addBook(book);
            watchers = store.getWatchersForBookOrSubject(
                    book.getId(), book.getSubject(), book.getCategory(), seller.getId());
        }

        for (String watcherId : watchers) {
            store.publishNotification("WISHLIST_MATCH", watcherId, book.getId(),
                    "New \"" + book.getSubject() + "\" book matching your wishlist: ["
                    + book.getId() + "] \"" + book.getTitle() + "\" by " + book.getSellerName());
        }
        store.publishNotification("BOOK_LISTED", "ALL", book.getId(),
                "New textbook listed: [" + book.getId() + "] \"" + book.getTitle() + "\" by " + book.getSellerName());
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
        boolean updated;
        boolean becameActive = false;
        Book book;
        List<String> watchers = Collections.emptyList();
        synchronized (store) {
            book = store.getBook(bookId);
            if (book == null) return false;

            String previousStatus = book.getStatus();
            editHistoryByBook.computeIfAbsent(book.getId(), k -> new LinkedList<>())
                    .push(new BookSnapshot(book));

            if (newTitle != null && !newTitle.trim().isEmpty()) book.setTitle(newTitle);
            if (newAuthor != null && !newAuthor.trim().isEmpty()) book.setAuthor(newAuthor);
            if (newPrice >= 0) book.setPrice(newPrice);
            if (newCondition != null) book.setCondition(newCondition);
            if (newType != null) book.setListingType(newType);
            if (newStatus != null && !newStatus.trim().isEmpty()) book.setStatus(newStatus);

            updated = store.updateBook(book);
            if (updated && !"Active".equalsIgnoreCase(previousStatus) && "Active".equalsIgnoreCase(book.getStatus())) {
                becameActive = true;
                watchers = store.getWatchersForBook(book.getId());
            }
        }
        if (becameActive) {
            for (String watcherId : watchers) {
                store.publishNotification("BOOK_REACTIVATED", watcherId, book.getId(),
                        "Wishlist book [" + book.getId() + "] \"" + book.getTitle() + "\" is Active again!");
            }
        }
        return updated;
    }

    public boolean undoLastBookUpdate(String bookId, String studentId) {
        synchronized (store) {
            Book book = store.getBook(bookId);
            if (book == null) return false;
            if (!book.getSellerId().equalsIgnoreCase(studentId)) {
                throw new SecurityException("Unauthorized: You can only undo edits on books that you listed.");
            }
            LinkedList<BookSnapshot> stack = editHistoryByBook.get(book.getId());
            if (stack == null || stack.isEmpty()) {
                return false;
            }
            BookSnapshot prev = stack.pop();
            book.setTitle(prev.title);
            book.setAuthor(prev.author);
            book.setPrice(prev.price);
            book.setCondition(prev.condition);
            book.setListingType(prev.listingType);
            book.setStatus(prev.status);
            store.logActivity("Reverted last update for book [" + book.getId() + "]");
            return store.updateBook(book);
        }
    }

    public ListIterator<Book> getCatalogListIterator() {
        return getAvailableBooks().listIterator();
    }

    public ListIterator<Book> getCatalogListIterator(List<Book> books) {
        return new ArrayList<>(books).listIterator();
    }

    public void recordRecentlyViewed(String studentId, String bookId) {
        if (studentId == null || bookId == null) return;
        if (store.getBook(bookId) != null) {
            store.recordRecentlyViewed(studentId, bookId);
        }
    }

    public List<Book> getRecentlyViewedBooks(String studentId) {
        List<String> ids = store.getRecentlyViewedBookIds(studentId);
        List<Book> books = new ArrayList<>();
        for (String id : ids) {
            Book b = store.getBook(id);
            if (b != null) {
                books.add(b);
            }
        }
        return books;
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
