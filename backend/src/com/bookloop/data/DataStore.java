package com.bookloop.data;

import com.bookloop.dao.*;
import com.bookloop.model.Book;
import com.bookloop.model.ExchangeRequest;
import com.bookloop.model.Message;
import com.bookloop.model.Rating;
import com.bookloop.model.RequestStatus;
import com.bookloop.model.Student;
import com.bookloop.persistence.FileStorageManager;
import com.bookloop.service.BookService;
import com.bookloop.service.ExchangeService;
import com.bookloop.service.MessageService;
import com.bookloop.service.RatingService;
import com.bookloop.service.StudentService;
import com.bookloop.threading.NotificationQueue;

import java.io.IOException;
import java.sql.SQLException;
import java.util.*;

// Singleton in-memory store holding students, books, requests, ratings, wishlists, messages, and logs.
public class DataStore {

    private static DataStore instance;

    private final Map<String, Student> studentsMap = new HashMap<>();
    private final Map<String, Book> booksMap = new HashMap<>();
    private final Map<String, ExchangeRequest> requestsMap = new HashMap<>();
    private final Map<String, LinkedHashSet<String>> wishlistsByStudent = new HashMap<>();
    private final Map<String, ArrayDeque<String>> recentlyViewedByStudent = new HashMap<>();

    private final Set<String> registeredEmails = new HashSet<>();
    private final TreeSet<String> uniqueSubjects = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    private final TreeSet<String> uniqueAuthors = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    private final LinkedHashSet<String> recentSearches = new LinkedHashSet<>();

    private final List<Rating> ratingsList = new ArrayList<>();
    private final List<Message> messagesList = new ArrayList<>();
    private final List<String> activityLog = new ArrayList<>();

    private final StudentDAO studentDAO = new StudentDAO();
    private final BookDAO bookDAO = new BookDAO();
    private final ExchangeRequestDAO requestDAO = new ExchangeRequestDAO();
    private final RatingDAO ratingDAO = new RatingDAO();
    private final WishlistDAO wishlistDAO = new WishlistDAO();
    private final MessageDAO messageDAO = new MessageDAO();

    private volatile boolean databaseConnected = false;
    private volatile boolean syncToDatabaseEnabled = true;
    private volatile NotificationQueue notificationQueue;

    private DataStore() {
    }

    public static synchronized DataStore getInstance() {
        if (instance == null) {
            instance = new DataStore();
        }
        return instance;
    }

    public void setNotificationQueue(NotificationQueue notificationQueue) {
        this.notificationQueue = notificationQueue;
    }

    public NotificationQueue getNotificationQueue() {
        return notificationQueue;
    }

    public void publishNotification(String eventType, String targetStudentId, String bookId, String message) {
        NotificationQueue q = this.notificationQueue;
        if (q == null || q.isClosed()) {
            return;
        }
        try {
            q.put(new NotificationQueue.NotificationEvent(eventType, targetStudentId, bookId, message));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // loads everything from csv files into memory, returns false agar files nhi mili
    public synchronized boolean loadFromFiles() throws IOException {
        if (!FileStorageManager.savedDataExists()) {
            return false;
        }

        clearAll();

        // students load krlo
        List<Student> loadedStudents = FileStorageManager.loadStudents();
        for (Student s : loadedStudents) {
            studentsMap.put(s.getId(), s);
            registeredEmails.add(s.getEmail().toLowerCase().trim());
        }

        // books load krlo
        List<Book> loadedBooks = FileStorageManager.loadBooks();
        for (Book b : loadedBooks) {
            booksMap.put(b.getId(), b);
            uniqueSubjects.add(b.getSubject());
            uniqueAuthors.add(b.getAuthor());
        }

        // requests load
        List<ExchangeRequest> loadedRequests = FileStorageManager.loadRequests();
        for (ExchangeRequest r : loadedRequests) {
            requestsMap.put(r.getId(), r);
        }

        // ratings load
        List<Rating> loadedRatings = FileStorageManager.loadRatings();
        ratingsList.addAll(loadedRatings);

        Map<String, LinkedHashSet<String>> loadedWishlists = FileStorageManager.loadWishlists();
        wishlistsByStudent.putAll(loadedWishlists);

        List<Message> loadedMessages = FileStorageManager.loadMessages();
        messagesList.addAll(loadedMessages);

        syncServiceCountersFromStore();
        try {
            int[] meta = FileStorageManager.loadMetadata();
            if (meta != null && meta.length >= 4) {
                StudentService.setNextStudentIdNum(Math.max(StudentService.getNextStudentIdNum(), meta[0]));
                BookService.setNextBookIdNum(Math.max(BookService.getNextBookIdNum(), meta[1]));
                ExchangeService.setNextRequestIdNum(Math.max(ExchangeService.getNextRequestIdNum(), meta[2]));
                RatingService.setNextRatingIdNum(Math.max(RatingService.getNextRatingIdNum(), meta[3]));
            }
        } catch (IOException ignored) {
            // Optional metadata file absent or unreadable; ID counters remain synced from loaded records.
        }

        logActivity("Loaded " + studentsMap.size() + " students, " + booksMap.size() +
                " books, " + requestsMap.size() + " requests from files.");
        return true;
    }

    private void syncServiceCountersFromStore() {
        StudentService.syncIdCounter(studentsMap.values());
        BookService.syncIdCounter(booksMap.values());
        ExchangeService.syncIdCounter(requestsMap.values());
        RatingService.syncIdCounter(ratingsList);
        MessageService.syncIdCounter(messagesList);
    }

    public boolean isDatabaseConnected() {
        return databaseConnected;
    }

    public void setDatabaseConnected(boolean databaseConnected) {
        this.databaseConnected = databaseConnected;
    }

    public void setSyncToDatabaseEnabled(boolean enabled) {
        this.syncToDatabaseEnabled = enabled;
    }

    private boolean shouldSyncDb() {
        return databaseConnected && syncToDatabaseEnabled;
    }

    private void handleDbSyncError(String operation, SQLException e) {
        logActivity("MySQL sync skipped during " + operation + ": " + e.getMessage());
    }

    public int getDatabaseStudentCount() throws SQLException {
        return studentDAO.count();
    }

    public void loadFromDatabase() throws SQLException {
        List<Student> loadedStudents = studentDAO.findAll();
        List<Book> loadedBooks = bookDAO.findAll();
        List<ExchangeRequest> loadedRequests = requestDAO.findAll();
        List<Rating> loadedRatings = ratingDAO.findAll();
        Map<String, LinkedHashSet<String>> loadedWishlists = wishlistDAO.findAll();
        List<Message> loadedMessages = messageDAO.findAll();

        synchronized (this) {
            clearAll();

            for (Student s : loadedStudents) {
                studentsMap.put(s.getId(), s);
                registeredEmails.add(s.getEmail().toLowerCase().trim());
            }

            for (Book b : loadedBooks) {
                booksMap.put(b.getId(), b);
                uniqueSubjects.add(b.getSubject());
                uniqueAuthors.add(b.getAuthor());
            }

            for (ExchangeRequest r : loadedRequests) {
                requestsMap.put(r.getId(), r);
            }

            ratingsList.addAll(loadedRatings);
            wishlistsByStudent.putAll(loadedWishlists);
            messagesList.addAll(loadedMessages);
            syncServiceCountersFromStore();

            logActivity("Loaded " + studentsMap.size() + " students, " + booksMap.size() +
                    " books, " + requestsMap.size() + " requests from MySQL.");
        }
    }

    public synchronized void saveToDatabase() throws SQLException {
        for (Student s : getAllStudents()) {
            studentDAO.insert(s);
        }
        for (Book b : getAllBooks()) {
            bookDAO.insert(b);
        }
        for (ExchangeRequest r : getAllRequests()) {
            requestDAO.insert(r);
        }
        for (Rating r : ratingsList) {
            ratingDAO.insert(r);
        }
        for (Map.Entry<String, LinkedHashSet<String>> entry : wishlistsByStudent.entrySet()) {
            for (String bookId : entry.getValue()) {
                wishlistDAO.insert(entry.getKey(), bookId);
            }
        }
        for (Message m : messagesList) {
            messageDAO.insert(m);
        }
    }

    public synchronized void saveToFiles() throws IOException {
        try {
            FileStorageManager.saveStudents(getAllStudents());
            FileStorageManager.saveBooks(getAllBooks());
            FileStorageManager.saveRequests(getAllRequests());
            FileStorageManager.saveRatings(new ArrayList<>(ratingsList));
            FileStorageManager.saveWishlists(wishlistsByStudent);
            FileStorageManager.saveMessages(new ArrayList<>(messagesList));
            FileStorageManager.saveMetadata(
                    StudentService.getNextStudentIdNum(),
                    BookService.getNextBookIdNum(),
                    ExchangeService.getNextRequestIdNum(),
                    RatingService.getNextRatingIdNum()
            );
            logActivity("All data saved to files successfully.");
        } catch (IOException e) {
            logActivity("Data save attempt failed.");
            throw e;
        }
    }

    public synchronized boolean addStudent(Student student) {
        if (student == null || student.getId() == null) return false;
        String emailLower = student.getEmail().toLowerCase().trim();
        if (registeredEmails.contains(emailLower)) {
            return false; // duplicate email allowed nhi h
        }
        studentsMap.put(student.getId(), student);
        registeredEmails.add(emailLower);
        if (shouldSyncDb()) {
            try {
                studentDAO.insert(student);
            } catch (SQLException e) {
                handleDbSyncError("addStudent", e);
            }
        }
        logActivity("New student registered: " + student.getName() + " (" + student.getCollege() + ")");
        return true;
    }

    public synchronized boolean updateStudent(Student student) {
        if (student == null || student.getId() == null || !studentsMap.containsKey(student.getId())) {
            return false;
        }
        studentsMap.put(student.getId(), student);
        if (shouldSyncDb()) {
            try {
                studentDAO.update(student);
            } catch (SQLException e) {
                handleDbSyncError("updateStudent", e);
            }
        }
        return true;
    }

    public synchronized Student getStudent(String id) {
        if (id == null) return null;
        return studentsMap.get(id.trim());
    }

    public synchronized Student getStudentByEmail(String email) {
        if (email == null) return null;
        for (Student s : studentsMap.values()) {
            if (s.getEmail().equalsIgnoreCase(email.trim())) {
                return s;
            }
        }
        return null;
    }

    public synchronized List<Student> getAllStudents() {
        return new ArrayList<>(studentsMap.values());
    }

    public synchronized boolean isEmailRegistered(String email) {
        return email != null && registeredEmails.contains(email.toLowerCase().trim());
    }

    public synchronized boolean addBook(Book book) {
        if (book == null || book.getId() == null) return false;

        booksMap.put(book.getId(), book);
        uniqueSubjects.add(book.getSubject());
        uniqueAuthors.add(book.getAuthor());
        if (shouldSyncDb()) {
            try {
                bookDAO.insert(book);
            } catch (SQLException e) {
                handleDbSyncError("addBook", e);
            }
        }

        logActivity("Book listed: \"" + book.getTitle() + "\" by " + book.getSellerName());
        return true;
    }

    public synchronized Book getBook(String id) {
        if (id == null) return null;
        return booksMap.get(id.trim());
    }

    public synchronized List<Book> getAllBooks() {
        return new ArrayList<>(booksMap.values());
    }

    public synchronized List<Book> getActiveBooks() {
        List<Book> active = new ArrayList<>();
        for (Book b : booksMap.values()) {
            if (b.isAvailable()) {
                active.add(b);
            }
        }
        return active;
    }

    public synchronized boolean updateBook(Book updatedBook) {
        if (updatedBook == null || !booksMap.containsKey(updatedBook.getId())) {
            return false;
        }
        booksMap.put(updatedBook.getId(), updatedBook);
        uniqueSubjects.add(updatedBook.getSubject());
        uniqueAuthors.add(updatedBook.getAuthor());
        if (shouldSyncDb()) {
            try {
                bookDAO.update(updatedBook);
            } catch (SQLException e) {
                handleDbSyncError("updateBook", e);
            }
        }
        logActivity("Book updated: [" + updatedBook.getId() + "] " + updatedBook.getTitle());
        return true;
    }

    public synchronized boolean deleteBook(String id) {
        if (id == null || !booksMap.containsKey(id)) {
            return false;
        }
        booksMap.remove(id);
        if (shouldSyncDb()) {
            try {
                bookDAO.delete(id);
            } catch (SQLException e) {
                handleDbSyncError("deleteBook", e);
            }
        }
        logActivity("Book removed from catalog: [" + id + "]");
        return true;
    }

    public synchronized Set<String> getUniqueSubjects() {
        TreeSet<String> snapshot = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        snapshot.addAll(uniqueSubjects);
        return Collections.unmodifiableSet(snapshot);
    }

    public synchronized Set<String> getUniqueAuthors() {
        TreeSet<String> snapshot = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        snapshot.addAll(uniqueAuthors);
        return Collections.unmodifiableSet(snapshot);
    }

    public synchronized boolean addRequest(ExchangeRequest request) {
        if (request == null || request.getId() == null) return false;
        requestsMap.put(request.getId(), request);
        if (shouldSyncDb()) {
            try {
                requestDAO.insert(request);
            } catch (SQLException e) {
                handleDbSyncError("addRequest", e);
            }
        }
        logActivity(request.getRequestType() + " request sent for: \"" + request.getBookTitle() + "\"");
        return true;
    }

    public synchronized boolean updateRequest(ExchangeRequest request) {
        if (request == null || request.getId() == null || !requestsMap.containsKey(request.getId())) {
            return false;
        }
        requestsMap.put(request.getId(), request);
        if (shouldSyncDb()) {
            try {
                requestDAO.update(request);
            } catch (SQLException e) {
                handleDbSyncError("updateRequest", e);
            }
        }
        return true;
    }

    public synchronized void syncAcceptRequest(ExchangeRequest request, Book targetBook) {
        if (!shouldSyncDb() || request == null) return;
        try {
            requestDAO.acceptRequestTransaction(request, targetBook);
        } catch (SQLException e) {
            handleDbSyncError("acceptRequestTransaction", e);
        }
    }

    public synchronized void syncCancelRequest(ExchangeRequest request, Book bookToReactivate) {
        if (!shouldSyncDb() || request == null) return;
        try {
            requestDAO.cancelRequestTransaction(request, bookToReactivate);
        } catch (SQLException e) {
            handleDbSyncError("cancelRequestTransaction", e);
        }
    }

    public synchronized void syncCompleteExchange(ExchangeRequest request, Book targetBook, Book offeredBook,
                                                  Student seller, Student requester) {
        if (!shouldSyncDb() || request == null) return;
        try {
            requestDAO.completeExchangeTransaction(request, targetBook, offeredBook, seller, requester);
        } catch (SQLException e) {
            handleDbSyncError("completeExchangeTransaction", e);
        }
    }

    public synchronized ExchangeRequest getRequest(String id) {
        if (id == null) return null;
        return requestsMap.get(id.trim());
    }

    public synchronized List<ExchangeRequest> getAllRequests() {
        return new ArrayList<>(requestsMap.values());
    }

    public synchronized List<ExchangeRequest> getRequestsForSeller(String sellerId) {
        List<ExchangeRequest> res = new ArrayList<>();
        for (ExchangeRequest req : requestsMap.values()) {
            if (req.getSellerId().equalsIgnoreCase(sellerId)) {
                res.add(req);
            }
        }
        Collections.sort(res); // date desc sort
        return res;
    }

    public synchronized List<ExchangeRequest> getRequestsByRequester(String requesterId) {
        List<ExchangeRequest> res = new ArrayList<>();
        for (ExchangeRequest req : requestsMap.values()) {
            if (req.getRequesterId().equalsIgnoreCase(requesterId)) {
                res.add(req);
            }
        }
        Collections.sort(res);
        return res;
    }

    public synchronized void addRating(Rating rating) {
        if (rating == null) return;
        ratingsList.add(rating);
        Student seller = getStudent(rating.getSellerId());
        if (seller != null) {
            seller.addRating(rating.getRating());
        }
        if (shouldSyncDb()) {
            try {
                ratingDAO.insert(rating);
                if (seller != null) {
                    studentDAO.update(seller);
                }
            } catch (SQLException e) {
                handleDbSyncError("addRating", e);
            }
        }
        logActivity("Review submitted for seller " + rating.getSellerId() + ": " + rating.getRating() + "★");
    }

    public synchronized List<Rating> getRatingsForSeller(String sellerId) {
        List<Rating> res = new ArrayList<>();
        for (Rating r : ratingsList) {
            if (r.getSellerId().equalsIgnoreCase(sellerId)) {
                res.add(r);
            }
        }
        return res;
    }

    public synchronized List<Rating> getAllRatings() {
        return Collections.unmodifiableList(new ArrayList<>(ratingsList));
    }

    public synchronized int purgeClosedRequests(String studentId) {
        if (studentId == null) return 0;
        int removed = 0;
        Iterator<Map.Entry<String, ExchangeRequest>> it = requestsMap.entrySet().iterator();
        while (it.hasNext()) {
            ExchangeRequest req = it.next().getValue();
            boolean involvesStudent = studentId.equalsIgnoreCase(req.getSellerId())
                    || studentId.equalsIgnoreCase(req.getRequesterId());
            boolean isClosed = req.getStatus() == RequestStatus.REJECTED
                    || req.getStatus() == RequestStatus.CANCELLED;
            if (involvesStudent && isClosed) {
                it.remove();
                removed++;
            }
        }
        if (removed > 0) {
            if (shouldSyncDb()) {
                try {
                    requestDAO.deleteClosedByStudent(studentId);
                } catch (SQLException e) {
                    handleDbSyncError("purgeClosedRequests", e);
                }
            }
            logActivity("Purged " + removed + " closed request(s) for student " + studentId);
        }
        return removed;
    }

    public synchronized boolean addToWishlist(String studentId, String bookId) {
        if (studentId == null || bookId == null) return false;
        LinkedHashSet<String> list = wishlistsByStudent.computeIfAbsent(
                studentId.trim(), k -> new LinkedHashSet<>());
        boolean added = list.add(bookId.trim());
        if (added) {
            if (shouldSyncDb()) {
                try {
                    wishlistDAO.insert(studentId.trim(), bookId.trim());
                } catch (SQLException e) {
                    handleDbSyncError("addToWishlist", e);
                }
            }
            logActivity("Added book [" + bookId + "] to wishlist of " + studentId);
        }
        return added;
    }

    public synchronized boolean removeFromWishlist(String studentId, String bookId) {
        if (studentId == null || bookId == null) return false;
        LinkedHashSet<String> list = wishlistsByStudent.get(studentId.trim());
        if (list == null) return false;
        boolean removed = list.remove(bookId.trim());
        if (removed) {
            if (shouldSyncDb()) {
                try {
                    wishlistDAO.delete(studentId.trim(), bookId.trim());
                } catch (SQLException e) {
                    handleDbSyncError("removeFromWishlist", e);
                }
            }
            logActivity("Removed book [" + bookId + "] from wishlist of " + studentId);
        }
        return removed;
    }

    public synchronized Set<String> getWishlistBookIds(String studentId) {
        if (studentId == null) return Collections.emptySet();
        LinkedHashSet<String> list = wishlistsByStudent.get(studentId.trim());
        return list == null ? Collections.emptySet() : Collections.unmodifiableSet(new LinkedHashSet<>(list));
    }

    public synchronized Map<String, LinkedHashSet<String>> getAllWishlists() {
        Map<String, LinkedHashSet<String>> copy = new HashMap<>();
        for (Map.Entry<String, LinkedHashSet<String>> e : wishlistsByStudent.entrySet()) {
            copy.put(e.getKey(), new LinkedHashSet<>(e.getValue()));
        }
        return copy;
    }

    public synchronized List<String> getWatchersForBook(String bookId) {
        List<String> watchers = new ArrayList<>();
        if (bookId == null) return watchers;
        String target = bookId.trim();
        for (Map.Entry<String, LinkedHashSet<String>> e : wishlistsByStudent.entrySet()) {
            if (e.getValue().contains(target)) {
                watchers.add(e.getKey());
            }
        }
        return watchers;
    }

    /**
     * Finds students who either directly watch {@code bookId} or have a book with a matching
     * subject/category on their wishlist (excluding {@code excludeStudentId}).
     */
    public synchronized Set<String> getWatchersForBookOrSubject(String bookId, String subject,
                                                               String category, String excludeStudentId) {
        Set<String> watchers = new LinkedHashSet<>();
        for (Map.Entry<String, LinkedHashSet<String>> entry : wishlistsByStudent.entrySet()) {
            String studentId = entry.getKey();
            if (excludeStudentId != null && excludeStudentId.equalsIgnoreCase(studentId)) {
                continue;
            }
            for (String wishedId : entry.getValue()) {
                if (bookId != null && bookId.equalsIgnoreCase(wishedId)) {
                    watchers.add(studentId);
                    break;
                }
                Book wishedBook = booksMap.get(wishedId);
                if (wishedBook != null) {
                    boolean sameSubject = subject != null && !subject.trim().isEmpty()
                            && subject.equalsIgnoreCase(wishedBook.getSubject());
                    boolean sameCategory = category != null && !category.trim().isEmpty()
                            && category.equalsIgnoreCase(wishedBook.getCategory());
                    if (sameSubject || sameCategory) {
                        watchers.add(studentId);
                        break;
                    }
                }
            }
        }
        return watchers;
    }

    public synchronized void addMessage(Message message) {
        if (message == null || message.getId() == null) return;
        messagesList.add(message);
        if (shouldSyncDb()) {
            try {
                messageDAO.insert(message);
            } catch (SQLException e) {
                handleDbSyncError("addMessage", e);
            }
        }
        logActivity("Message sent from " + message.getSenderId() + " to " + message.getReceiverId());
    }

    public synchronized void syncMarkConversationRead(String readerId, String otherStudentId) {
        if (!shouldSyncDb()) return;
        try {
            messageDAO.markConversationRead(readerId, otherStudentId);
        } catch (SQLException e) {
            handleDbSyncError("markConversationRead", e);
        }
    }

    public synchronized List<Message> getAllMessages() {
        return Collections.unmodifiableList(new ArrayList<>(messagesList));
    }

    public synchronized void recordRecentlyViewed(String studentId, String bookId) {
        if (studentId == null || bookId == null) return;
        ArrayDeque<String> deque = recentlyViewedByStudent.computeIfAbsent(
                studentId.trim(), k -> new ArrayDeque<>());
        String id = bookId.trim();
        deque.remove(id);
        deque.addFirst(id);
        while (deque.size() > 5) {
            deque.removeLast();
        }
    }

    public synchronized List<String> getRecentlyViewedBookIds(String studentId) {
        if (studentId == null) return Collections.emptyList();
        ArrayDeque<String> deque = recentlyViewedByStudent.get(studentId.trim());
        return deque == null ? Collections.emptyList() : new ArrayList<>(deque);
    }

    public synchronized void recordSearchKeyword(String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) return;
        String trimmed = keyword.trim();
        recentSearches.remove(trimmed);
        if (recentSearches.size() >= 10) {
            Iterator<String> it = recentSearches.iterator();
            if (it.hasNext()) {
                it.next();
                it.remove();
            }
        }
        recentSearches.add(trimmed);
    }

    public synchronized List<String> getRecentSearches() {
        return Collections.unmodifiableList(new ArrayList<>(recentSearches));
    }

    public synchronized void logActivity(String log) {
        activityLog.add(0, "[" + new Date() + "] " + log);
        if (activityLog.size() > 50) {
            activityLog.remove(activityLog.size() - 1);
        }
    }

    public synchronized List<String> getActivityLog() {
        return Collections.unmodifiableList(new ArrayList<>(activityLog));
    }

    public synchronized void clearAll() {
        studentsMap.clear();
        booksMap.clear();
        requestsMap.clear();
        wishlistsByStudent.clear();
        recentlyViewedByStudent.clear();
        registeredEmails.clear();
        uniqueSubjects.clear();
        uniqueAuthors.clear();
        ratingsList.clear();
        messagesList.clear();
        activityLog.clear();
        recentSearches.clear();
    }
}
