package com.bookloop;

import com.bookloop.comparator.BookPriceAscendingComparator;
import com.bookloop.dao.*;
import com.bookloop.data.DataStore;
import com.bookloop.data.DummyData;
import com.bookloop.db.DBConnection;
import com.bookloop.exception.ValidationException;
import com.bookloop.model.*;
import com.bookloop.persistence.CsvExportService;
import com.bookloop.persistence.CsvImportService;
import com.bookloop.persistence.FileStorageManager;
import com.bookloop.service.*;
import com.bookloop.threading.AutoSaveManager;
import com.bookloop.threading.NotificationQueue;
import com.bookloop.threading.NotificationWorker;
import com.bookloop.threading.ThreadMonitor;
import com.bookloop.util.GenericCollectionUtil;
import com.bookloop.util.ValidationUtil;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

// milestone 3 ke saare features ka test suite (recs, analytics, validation, exports, threading, CSV import & JDBC)
public class Milestone3VerificationTest {

    private static int testsPassed = 0;
    private static int testsSkipped = 0;
    private static int totalTests = 0;

    public static void main(String[] args) {
        System.out.println("================================================================================");
        System.out.println("   BOOKLOOP BACKEND - MILESTONE 3 AUTOMATED VERIFICATION TEST SUITE");
        System.out.println("================================================================================");

        DataStore store = DataStore.getInstance();
        StudentService studentService = new StudentService(store);
        BookService bookService = new BookService(store);
        ExchangeService exchangeService = new ExchangeService(store);
        RatingService ratingService = new RatingService(store);

        // load initial data
        DummyData.initialize(store);

        BookRecommendationService recService = new BookRecommendationService(store);
        ProjectReportService reportService = new ProjectReportService(store);
        CsvExportService exportService = new CsvExportService("exports");
        CsvImportService importService = new CsvImportService();
        WishlistService wishlistService = new WishlistService(store);
        MessageService messageService = new MessageService(store);

        test("M3-01: Recommendation - Smart Personalization for Student Context", () -> {
            Student aarav = studentService.getStudentById("STU101"); // DTU, CSE, Sem 5
            assertCondition(aarav != null, "Student STU101 exists");

            List<Book> recs = recService.recommendForStudent(aarav, 5);
            assertCondition(!recs.isEmpty(), "Recommendations generated for Aarav");
            assertCondition(recs.size() <= 5, "Result obeys limit parameter");

            // khud ki listed book recommend nhi honi chahiye
            for (Book b : recs) {
                assertCondition(!b.getSellerId().equalsIgnoreCase(aarav.getId()),
                        "Invariant Violated: Recommended student's own book: " + b.getId());
                assertCondition(b.isAvailable(),
                        "Invariant Violated: Recommended unavailable book: " + b.getId());
            }

            // top rec check
            Book topRec = recs.get(0);
            assertCondition(topRec != null, "Top recommendation exists");
            assertCondition(topRec.getSellerRating() >= 4.0, "Top recommendation has high seller rating");
        });

        test("M3-02: Recommendation - Semester-Based Filtering & Exclusion", () -> {
            int targetSem = 3;
            Student priya = studentService.getStudentById("STU102");
            List<Book> sem3Recs = recService.recommendBySemester(targetSem, priya.getId());

            assertCondition(!sem3Recs.isEmpty(), "Semester 3 recommendations found");
            for (Book b : sem3Recs) {
                assertCondition(b.getSemester() == targetSem, "Book matches target semester 3");
                assertCondition(!b.getSellerId().equalsIgnoreCase(priya.getId()), "Excludes Priya's own listings");
                assertCondition(b.isAvailable(), "Only available books recommended");
            }
        });

        test("M3-03: Recommendation - Subject Interests with Lambdas & Streams", () -> {
            List<String> interests = Arrays.asList("Algorithms", "Operating Systems");
            List<Book> subjectRecs = recService.recommendBySubjects(interests, "STU101");

            assertCondition(!subjectRecs.isEmpty(), "Subject recommendations found");
            for (Book b : subjectRecs) {
                boolean matchesSubject = b.getSubject().equalsIgnoreCase("Algorithms") ||
                                         b.getSubject().equalsIgnoreCase("Operating Systems") ||
                                         b.getTitle().contains("Algorithms") ||
                                         b.getTitle().contains("Operating");
                assertCondition(matchesSubject, "Book matches subject keywords: " + b.getTitle());
                assertCondition(!b.getSellerId().equalsIgnoreCase("STU101"), "Excludes STU101");
            }
        });

        test("M3-04: Recommendation - Price Range & Budget Filtering (Sorted Ascending)", () -> {
            double minPrice = 300.0;
            double maxPrice = 600.0;
            List<Book> budgetRecs = recService.recommendByPriceRange(minPrice, maxPrice, null);

            assertCondition(!budgetRecs.isEmpty(), "Budget recommendations found");
            for (int i = 0; i < budgetRecs.size(); i++) {
                Book b = budgetRecs.get(i);
                assertCondition(b.getPrice() >= minPrice && b.getPrice() <= maxPrice,
                        "Book price within Rs. 300 - 600: " + b.getPrice());
                if (i > 0) {
                    assertCondition(b.getPrice() >= budgetRecs.get(i - 1).getPrice(),
                            "Recommendations sorted ascending by price");
                }
            }
        });

        test("M3-05: Recommendation - Distinct Available Subjects & Explanation Reasons", () -> {
            List<String> distinctSubjects = recService.getAvailableDistinctSubjects();
            assertCondition(!distinctSubjects.isEmpty(), "Distinct subjects list is non-empty");

            // check all subjects are unique
            Set<String> set = new HashSet<>(distinctSubjects);
            assertCondition(distinctSubjects.size() == set.size(), "All subjects in list are distinct");

            // check reason string
            Book testBook = bookService.getBookById("BK201"); // Algorithms
            Student student = studentService.getStudentById("STU101");
            String reason = recService.getRecommendationReason(testBook, student);
            assertCondition(reason != null && !reason.trim().isEmpty(), "Generated non-empty recommendation reason");
            assertCondition(reason.contains("★") || reason.contains("Semester") || reason.contains("curriculum"),
                    "Reason includes rating or curriculum context");
        });

        test("M3-06: Analytics - Core Platform Aggregate Metrics & KPIs", () -> {
            int students = reportService.getTotalRegisteredStudents();
            int books = reportService.getTotalListedBooks();
            long available = reportService.getAvailableBooksCount();
            long forSale = reportService.getBooksAvailableForSaleCount();
            long forExchange = reportService.getBooksAvailableForExchangeCount();
            double avgRating = reportService.getAverageSellerRating();
            double totalVal = reportService.getTotalCatalogValuation();

            assertCondition(students >= 9, "Total registered students >= 9, got: " + students);
            assertCondition(books >= 24, "Total listed books >= 24, got: " + books);
            assertCondition(available > 0, "Available books > 0, got: " + available);
            assertCondition(forSale > 0, "Books available for sale > 0, got: " + forSale);
            assertCondition(forExchange > 0, "Books available for exchange > 0, got: " + forExchange);
            assertCondition(avgRating >= 1.0 && avgRating <= 5.0, "Platform average rating bounded, got: " + avgRating);
            assertCondition(totalVal > 0.0, "Total catalog valuation positive, got: " + totalVal);
        });

        test("M3-07: Analytics - Subject Popularity Ranking (HashMap + Stream sorting)", () -> {
            Map<String, Long> popular = reportService.getSubjectPopularityMap();
            assertCondition(!popular.isEmpty(), "Subject popularity map non-empty");

            // count descending hona chahiye
            long previousCount = Long.MAX_VALUE;
            for (Map.Entry<String, Long> entry : popular.entrySet()) {
                assertCondition(entry.getValue() <= previousCount, "Popularity map properly sorted descending");
                previousCount = entry.getValue();
            }
        });

        test("M3-08: Analytics - Alphabetical Subject Index (TreeMap Naturally Sorted Keys)", () -> {
            TreeMap<String, Long> sortedSubjects = reportService.getSubjectsSortedAlphabetically();
            assertCondition(!sortedSubjects.isEmpty(), "Alphabetical subjects map non-empty");

            String previousKey = "";
            for (String key : sortedSubjects.keySet()) {
                if (!previousKey.isEmpty()) {
                    assertCondition(key.compareToIgnoreCase(previousKey) >= 0,
                            "TreeMap maintains natural alphabetical key order: " + previousKey + " <= " + key);
                }
                previousKey = key;
            }
        });

        test("M3-09: Analytics - Semester Distribution Matrix (Native 1D Array)", () -> {
            int[] semDist = reportService.getSemesterDistribution();
            assertCondition(semDist.length == 9, "1D array has 9 slots (index 1..8 for semesters)");

            int totalSum = 0;
            for (int s = 1; s <= 8; s++) {
                totalSum += semDist[s];
                assertCondition(semDist[s] >= 0, "Non-negative book count for semester " + s);
            }
            assertCondition(totalSum == reportService.getTotalListedBooks(),
                    "Array element sum (" + totalSum + ") equals total listed books (" + reportService.getTotalListedBooks() + ")");
        });

        test("M3-10: Analytics - Top Active Sellers Leaderboard & Composite Scoring", () -> {
            List<ProjectReportService.SellerActivity> topSellers = reportService.getMostActiveSellers(5);
            assertCondition(!topSellers.isEmpty(), "Top sellers leaderboard generated");
            assertCondition(topSellers.size() <= 5, "Obeys limit parameter");

            // score descending order check
            for (int i = 1; i < topSellers.size(); i++) {
                assertCondition(topSellers.get(i - 1).getTotalActivityScore() >= topSellers.get(i).getTotalActivityScore(),
                        "Leaderboard sorted descending by activity score");
            }
        });

        test("M3-11: Analytics - Formatted Comprehensive Dashboard Report (StringBuilder)", () -> {
            String fullReport = reportService.generateComprehensiveReport();
            assertCondition(fullReport != null && !fullReport.isEmpty(), "Comprehensive report string generated");
            assertCondition(fullReport.contains("CORE PLATFORM METRICS"), "Contains Section 1");
            assertCondition(fullReport.contains("TRANSACTION & EXCHANGE REQUEST LIFECYCLE"), "Contains Section 2");
            assertCondition(fullReport.contains("TEXTBOOK DISTRIBUTION ACROSS SEMESTERS"), "Contains Section 3");
            assertCondition(fullReport.contains("TOP MOST POPULAR ACADEMIC SUBJECTS"), "Contains Section 4");
            assertCondition(fullReport.contains("MOST ACTIVE STUDENT SELLERS LEADERBOARD"), "Contains Section 5");
            assertCondition(fullReport.contains("CAMPUS & UNIVERSITY PARTICIPATION"), "Contains Section 6");
        });

        test("M3-12: ValidationUtil - Valid Inputs Pass Without Exception", () -> {
            // Student
            ValidationUtil.validateStudent(
                    "Harshita Nair", "harshita.nair@dtu.ac.in", "+91 98765 43210",
                    "Delhi Technological University", "Computer Science", 4
            );

            // Book
            ValidationUtil.validateBook(
                    "Database Management Systems", "Raghu Ramakrishnan", "978-0072465631",
                    "Database Systems", 4, 520.0, ListingType.FOR_SALE
            );

            // Exchange Request
            ValidationUtil.validateExchangeRequest("BK201", "STU102", "STU101", "Purchase", null);

            // Peer Rating
            ValidationUtil.validateRating("STU102", "STU101", 5.0, "Great book and fast handoff!");

            // System IDs
            ValidationUtil.validateStudentId("STU101");
            ValidationUtil.validateBookId("BK201");
            ValidationUtil.validateRequestId("REQ301");
            ValidationUtil.validateRatingId("REV401");
        });

        test("M3-13: ValidationUtil - Student Validation Failure with Custom ValidationException", () -> {
            // Blank name
            boolean caughtBlankName = false;
            try {
                ValidationUtil.validateStudent("", "name@dtu.ac.in", "+91 98765 43210", "DTU", "CSE", 3);
            } catch (ValidationException e) {
                caughtBlankName = true;
                assertCondition("name".equals(e.getFieldName()), "Field name is 'name'");
            }
            assertCondition(caughtBlankName, "Blank student name rejected");

            // Invalid email domain
            boolean caughtBadEmail = false;
            try {
                ValidationUtil.validateStudent("Aryan", "not-an-email", "+91 98765 43210", "DTU", "CSE", 3);
            } catch (ValidationException e) {
                caughtBadEmail = true;
                assertCondition("email".equals(e.getFieldName()), "Field name is 'email'");
            }
            assertCondition(caughtBadEmail, "Invalid email format rejected");

            // Invalid phone
            boolean caughtBadPhone = false;
            try {
                ValidationUtil.validateStudent("Aryan", "aryan@dtu.ac.in", "12345", "DTU", "CSE", 3);
            } catch (ValidationException e) {
                caughtBadPhone = true;
                assertCondition("phone".equals(e.getFieldName()), "Field name is 'phone'");
            }
            assertCondition(caughtBadPhone, "Invalid phone number rejected");

            // Semester out of bounds
            boolean caughtBadSem = false;
            try {
                ValidationUtil.validateSemester(9);
            } catch (ValidationException e) {
                caughtBadSem = true;
                assertCondition("semester".equals(e.getFieldName()), "Field name is 'semester'");
            }
            assertCondition(caughtBadSem, "Out-of-bounds semester (9) rejected");
        });

        test("M3-14: ValidationUtil - Book Validation Failure (Price & Titles)", () -> {
            // Negative price
            boolean caughtNegativePrice = false;
            try {
                ValidationUtil.validatePrice(-25.0);
            } catch (ValidationException e) {
                caughtNegativePrice = true;
                assertCondition("price".equals(e.getFieldName()), "Field name is 'price'");
            }
            assertCondition(caughtNegativePrice, "Negative price rejected");

            // Blank title
            boolean caughtBlankTitle = false;
            try {
                ValidationUtil.validateBookTitle("   ");
            } catch (ValidationException e) {
                caughtBlankTitle = true;
                assertCondition("title".equals(e.getFieldName()), "Field name is 'title'");
            }
            assertCondition(caughtBlankTitle, "Blank book title rejected");

            // For sale book with 0 price
            boolean caughtZeroPriceSale = false;
            try {
                ValidationUtil.validateBook("Valid Title", "Valid Author", "", "Math", 1, 0.0, ListingType.FOR_SALE);
            } catch (ValidationException e) {
                caughtZeroPriceSale = true;
            }
            assertCondition(caughtZeroPriceSale, "For sale book with Rs. 0 rejected");
        });

        test("M3-15: ValidationUtil - Prevention of Self-Trading & Self-Rating", () -> {
            // Self-trading prevention
            boolean caughtSelfTrade = false;
            try {
                ValidationUtil.validateExchangeRequest("BK201", "STU101", "STU101", "Purchase", null);
            } catch (ValidationException e) {
                caughtSelfTrade = true;
                assertCondition(e.getMessage().toLowerCase().contains("self"), "Rejects self-trading explicitly");
            }
            assertCondition(caughtSelfTrade, "Self-trade attempt strictly rejected");

            // Self-rating prevention
            boolean caughtSelfRating = false;
            try {
                ValidationUtil.validateRating("STU101", "STU101", 5.0, "Great seller!");
            } catch (ValidationException e) {
                caughtSelfRating = true;
                assertCondition(e.getMessage().toLowerCase().contains("themselves") ||
                                e.getMessage().toLowerCase().contains("own"), "Rejects self-rating explicitly");
            }
            assertCondition(caughtSelfRating, "Self-rating attempt strictly rejected");
        });

        test("M3-16: ValidationUtil - Rating Score Boundary Validation", () -> {
            // Rating < 1.0
            boolean caughtLow = false;
            try {
                ValidationUtil.validateRatingScore(0.5);
            } catch (ValidationException e) {
                caughtLow = true;
            }
            assertCondition(caughtLow, "Rating < 1.0 rejected");

            // Rating > 5.0
            boolean caughtHigh = false;
            try {
                ValidationUtil.validateRatingScore(5.5);
            } catch (ValidationException e) {
                caughtHigh = true;
            }
            assertCondition(caughtHigh, "Rating > 5.0 rejected");
        });

        test("M3-17: CsvExportService - Batch Export All 5 Datasets to exports/ Directory", () -> {
            List<CsvExportService.ExportResult> results = exportService.exportAll(store, reportService);
            assertCondition(results.size() == 5, "Exported exactly 5 datasets: students, books, requests, ratings, analytics");

            for (CsvExportService.ExportResult res : results) {
                assertCondition(res.isSuccess(), "Export succeeded for: " + res.getFileName());
                assertCondition(res.getRecordCount() > 0, "Records exported > 0 for: " + res.getFileName());
                assertCondition(res.getFileSizeBytes() > 0, "File size > 0 bytes for: " + res.getFileName());

                File f = new File(res.getFullPath());
                assertCondition(f.exists(), "Export file exists on disk: " + f.getAbsolutePath());
            }

            // check exported csv can be read back
            File stuFile = new File("exports/students_export.csv");
            try (BufferedReader reader = new BufferedReader(new FileReader(stuFile))) {
                String header = reader.readLine();
                assertCondition(header != null && header.contains("Student_ID") && header.contains("Full_Name"),
                        "students_export.csv contains valid standard header");
                String line1 = reader.readLine();
                assertCondition(line1 != null && line1.contains("STU"), "Data row contains STU record");
            }
        });

        test("M3-18: CsvExportService - Strict Protection of Persistence Files", () -> {
            // data/ folder me export allow nhi hona chahiye
            boolean protectedFromOverwrite = false;
            try {
                exportService.exportStudents(store.getAllStudents(), "data/students.csv");
            } catch (SecurityException e) {
                protectedFromOverwrite = true;
                assertCondition(e.getMessage().contains("collides with persistence directory"),
                        "Proper security message explaining persistence file protection");
            }
            assertCondition(protectedFromOverwrite, "CsvExportService strictly protected persistence files from overwrite");
        });

        test("M3-19: Concurrency - Concurrent Read Access to Recommendations & Reports", () -> {
            final boolean[] failed = {false};
            int threadCount = 6;
            Thread[] threads = new Thread[threadCount];

            for (int i = 0; i < threadCount; i++) {
                final int idx = i;
                threads[i] = new Thread(() -> {
                    try {
                        Student s = store.getStudent("STU10" + (1 + (idx % 5)));
                        List<Book> recs = recService.recommendForStudent(s, 5);
                        assertCondition(!recs.isEmpty(), "Thread " + idx + " got recs");

                        String report = reportService.generateComprehensiveReport();
                        assertCondition(report.length() > 500, "Thread " + idx + " got report");
                    } catch (Throwable t) {
                        failed[0] = true;
                    }
                }, "TestConcurrentReader-" + i);
                threads[i].start();
            }

            for (Thread t : threads) {
                t.join(2000);
            }
            assertCondition(!failed[0], "Concurrent recommendation and report queries executed without race conditions");
        });

        test("M3-20: End-to-End Integration: Add Validated Listing & Immediate Recommendation", () -> {
            Student seller = studentService.getStudentById("STU103");
            Book newListing = bookService.addBook(
                    "Cloud Computing Principles and Paradigms", "Rajkumar Buyya", "978-0470887998",
                    "Cloud Computing", "Computer Science", 6, "1st Edition",
                    Condition.LIKE_NEW, 550.0, ListingType.BOTH, "Distributed Systems",
                    "Comprehensive cloud reference textbook.", seller
            );
            assertCondition(newListing != null, "New validated book added");

            // check newly added book shows up in recs immediately
            Student buyer = studentService.getStudentById("STU101");
            List<Book> cloudRecs = recService.recommendBySubjects(Collections.singletonList("Cloud Computing"), buyer.getId());
            assertCondition(!cloudRecs.isEmpty(), "New book immediately discoverable by recommendation engine");
            assertCondition(cloudRecs.stream().anyMatch(b -> b.getId().equals(newListing.getId())),
                    "Newly added book included in recommendation results");

            // test book hata do last me
            bookService.deleteBook(newListing.getId(), seller.getId());
        });

        test("M3-21: WishlistService & LinkedHashSet Ordering / Watcher Lookup", () -> {
            assertCondition(wishlistService.isInWishlist("STU101", "BK201"), "Baseline wishlist loaded for STU101");
            boolean added = wishlistService.addToWishlist("STU101", "BK202");
            assertCondition(added, "Added BK202 to STU101 wishlist");
            boolean duplicate = wishlistService.addToWishlist("STU101", "BK202");
            assertCondition(!duplicate, "LinkedHashSet rejected duplicate wishlist entry");

            boolean selfRejected = false;
            try {
                wishlistService.addToWishlist("STU101", "BK205");
            } catch (IllegalArgumentException e) {
                selfRejected = true;
            }
            assertCondition(selfRejected, "Prevented wishlisting own listed book");

            List<Student> watchers = wishlistService.getWatchersForBook("BK202");
            assertCondition(watchers.stream().anyMatch(s -> "STU101".equals(s.getId())), "Watcher lookup found STU101");
            assertCondition(wishlistService.removeFromWishlist("STU101", "BK202"), "Removed BK202 from wishlist");
        });

        test("M3-22: MessageService: Peer Messaging, Inbox, Threads & Mark Read", () -> {
            int beforeUnread = messageService.getUnreadCount("STU101");
            Message sent = messageService.sendMessage("STU102", "STU101", "BK201", "Is CLRS available today?");
            assertCondition(sent != null && !sent.isRead(), "Message starts unread");
            assertCondition(messageService.getUnreadCount("STU101") == beforeUnread + 1, "Unread count incremented");

            List<Message> thread = messageService.getConversation("STU101", "STU102");
            assertCondition(thread.stream().anyMatch(m -> m.getId().equals(sent.getId())), "Conversation thread contains sent message");

            int marked = messageService.markConversationRead("STU101", "STU102");
            assertCondition(marked >= 1, "Marked unread thread messages as read");
            assertCondition(messageService.getUnreadCount("STU101") == beforeUnread, "Unread count restored after reading");

            boolean selfMsgBlocked = false;
            try {
                messageService.sendMessage("STU101", "STU101", "", "Hello me");
            } catch (IllegalArgumentException e) {
                selfMsgBlocked = true;
            }
            assertCondition(selfMsgBlocked, "Self-messaging blocked");
        });

        test("M3-23: Recently Viewed (ArrayDeque) & Undo Last Edit (LinkedList)", () -> {
            String[] viewSequence = {"BK201", "BK202", "BK203", "BK204", "BK206", "BK207"};
            for (String id : viewSequence) {
                bookService.recordRecentlyViewed("STU101", id);
            }
            List<Book> recent = bookService.getRecentlyViewedBooks("STU101");
            assertCondition(recent.size() == 5, "ArrayDeque caps recently viewed at 5 books");
            assertCondition("BK207".equals(recent.get(0).getId()), "Most recently viewed book is first");
            assertCondition(recent.stream().noneMatch(b -> "BK201".equals(b.getId())), "Oldest viewed evicted");

            // undo edit wala check
            Book bk205 = bookService.getBookById("BK205");
            double origPrice = bk205.getPrice();
            assertCondition(bookService.updateBookDetails("BK205", null, null, 999.0, null, null, null), "Book price updated");
            assertCondition(bookService.getBookById("BK205").getPrice() == 999.0, "Updated price reflected");
            assertCondition(bookService.undoLastBookUpdate("BK205", "STU101"), "Undo reverted last update");
            assertCondition(bookService.getBookById("BK205").getPrice() == origPrice, "Original price restored via LinkedList stack");
        });

        test("M3-24: PriorityQueue Pending Ranking & Iterator.remove() Closed Cleanup", () -> {
            Student seller = studentService.getStudentById("STU102");
            Student requesterA = studentService.getStudentById("STU105"); // rating 4.6
            Student requesterB = studentService.getStudentById("STU104"); // rating 5.0
            Book offeredByB = bookService.getBooksBySeller("STU104").get(0);

            ExchangeRequest purchaseLow = exchangeService.createRequest(
                    "BK216", requesterA, "Purchase", null, "Buy BK216");
            ExchangeRequest exchangeHigh = exchangeService.createRequest(
                    "BK216", requesterB, "Exchange", offeredByB.getId(), "Swap BK216");

            List<ExchangeRequest> ranked = exchangeService.getPriorityPendingRequests(seller.getId());
            assertCondition(!ranked.isEmpty() && ranked.get(0).getId().equals(exchangeHigh.getId()),
                    "PriorityQueue ranks Exchange before Purchase and higher requester rating first");

            assertCondition(exchangeService.rejectRequest(purchaseLow.getId(), seller.getId()), "Rejected request");
            assertCondition(exchangeService.cancelRequest(exchangeHigh.getId(), requesterB.getId()), "Cancelled request");

            int purged = exchangeService.purgeClosedRequests(seller.getId());
            assertCondition(purged >= 2, "Iterator.remove() purged closed requests: " + purged);
            assertCondition(exchangeService.getRequestById(purchaseLow.getId()) == null, "Purged request removed from DataStore");
        });

        test("M3-25: ListIterator, TreeSet Sorted Indexes & GenericCollectionUtil", () -> {
            List<Book> available = bookService.getAvailableBooks();
            ListIterator<Book> it = bookService.getCatalogListIterator(available);
            assertCondition(it.hasNext(), "ListIterator starts with next");
            Book first = it.next();
            assertCondition(it.hasPrevious(), "ListIterator can move backward");
            Book back = it.previous();
            assertCondition(first.getId().equals(back.getId()), "ListIterator previous() returns same item");

            Set<String> subjects = store.getUniqueSubjects();
            Set<String> authors = store.getUniqueAuthors();
            assertCondition(!subjects.isEmpty() && !authors.isEmpty(), "TreeSet subject/author indexes populated");

            List<Book> filtered = GenericCollectionUtil.filterByPredicate(available, b -> b.getPrice() <= 400.0);
            assertCondition(filtered.stream().allMatch(b -> b.getPrice() <= 400.0), "Bounded wildcard predicate filter passed");
            GenericCollectionUtil.PagedResult<Book> page = GenericCollectionUtil.paginate(available, 2, 4);
            assertCondition(page.getPage() == 2 && page.hasPrevious(), "GenericCollectionUtil.paginate works");
            Optional<Book> cheapest = GenericCollectionUtil.findMin(available, new BookPriceAscendingComparator());
            assertCondition(cheapest.isPresent(), "GenericCollectionUtil.findMin found cheapest book");
        });

        test("M3-26: Producer-Consumer NotificationQueue (wait/notifyAll), NotificationWorker & ThreadMonitor", () -> {
            // capacity 2 pe wait/notifyAll check kar rahe hain
            NotificationQueue smallQueue = new NotificationQueue(2);
            smallQueue.put("T", "STU101", "BK201", "Event 1");
            smallQueue.put("T", "STU101", "BK201", "Event 2");
            assertCondition(smallQueue.isFull(), "Bounded queue full at capacity 2");

            final boolean[] thirdEnqueued = {false};
            Thread blockedProducer = new Thread(() -> {
                try {
                    smallQueue.put("T", "STU101", "BK201", "Event 3");
                    thirdEnqueued[0] = true;
                } catch (InterruptedException ignored) {
                    // expected on interrupt
                }
            }, "TestBlockedProducer");
            blockedProducer.start();
            Thread.sleep(100);
            assertCondition(!thirdEnqueued[0] && blockedProducer.getState() == Thread.State.WAITING,
                    "Producer waits via wait() while queue is full");

            assertCondition(smallQueue.take() != null, "Consumer took Event 1 and notified producer");
            blockedProducer.join(1000);
            assertCondition(thirdEnqueued[0], "Blocked producer woke via notifyAll() and enqueued Event 3");

            // NotificationWorker + audit.log + ThreadMonitor end-to-end check
            File auditFile = new File("data/audit.log");
            long beforeLen = auditFile.exists() ? auditFile.length() : 0L;
            NotificationQueue liveQueue = new NotificationQueue(16);
            NotificationWorker worker = new NotificationWorker(liveQueue);
            store.setNotificationQueue(liveQueue);
            Thread workerThread = worker.start();

            try {
                // accepted request cancel karke dekhte hain ki watcher ko BOOK_REACTIVATED alert milta hai ya nahi
                Student seller = studentService.getStudentById("STU102");
                Student buyer = studentService.getStudentById("STU103");
                wishlistService.addToWishlist("STU101", "BK212");
                ExchangeRequest req = exchangeService.createRequest("BK212", buyer, "Purchase", null, "Need COA");
                exchangeService.acceptRequest(req.getId(), seller.getId());
                exchangeService.cancelRequest(req.getId(), buyer.getId());

                long deadline = System.currentTimeMillis() + 2000;
                while (worker.getProcessedCount() < 2 && System.currentTimeMillis() < deadline) {
                    Thread.sleep(25);
                }

                assertCondition(worker.getProcessedCount() >= 2, "NotificationWorker consumed async events");
                assertCondition(!worker.getAlertsForStudent("STU101").isEmpty(), "Wishlist watcher STU101 received reactivation alert");
                assertCondition(auditFile.exists() && auditFile.length() > beforeLen, "NotificationWorker appended to data/audit.log");

                AutoSaveManager autoSave = new AutoSaveManager(store, 60000);
                autoSave.start();
                List<ThreadMonitor.ThreadInfo> threads =
                        ThreadMonitor.getBackendThreadsSnapshot(autoSave, workerThread);
                autoSave.shutdown();
                autoSave.join(1000);

                assertCondition(threads.stream().anyMatch(t -> "Notification-Worker".equals(t.getName()) && t.isDaemon()),
                        "ThreadMonitor captured Notification-Worker daemon thread");
                assertCondition(threads.stream().anyMatch(t -> "AutoSave-Daemon".equals(t.getName()) && t.isDaemon()),
                        "ThreadMonitor captured AutoSave-Daemon thread");
                assertCondition(threads.stream().anyMatch(t -> "main".equals(t.getName())),
                        "ThreadMonitor captured main thread");
            } finally {
                worker.shutdown();
                worker.join(1000);
                store.setNotificationQueue(null);
            }
        });

        test("M3-27: Concurrent Double-Booking Prevention in ExchangeService.acceptRequest()", () -> {
            Student seller = studentService.getStudentById("STU102");
            String[] requesterIds = {"STU101", "STU103", "STU104", "STU105", "STU106", "STU107"};
            List<ExchangeRequest> competing = new ArrayList<>();
            for (String rid : requesterIds) {
                competing.add(exchangeService.createRequest("BK201", studentService.getStudentById(rid),
                        "Purchase", null, "Concurrent bid by " + rid));
            }

            CountDownLatch ready = new CountDownLatch(competing.size());
            CountDownLatch start = new CountDownLatch(1);
            CountDownLatch done = new CountDownLatch(competing.size());
            AtomicInteger acceptedCount = new AtomicInteger(0);
            AtomicInteger rejectedCount = new AtomicInteger(0);

            for (ExchangeRequest req : competing) {
                new Thread(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        if (exchangeService.acceptRequest(req.getId(), seller.getId())) {
                            acceptedCount.incrementAndGet();
                        }
                    } catch (IllegalStateException e) {
                        rejectedCount.incrementAndGet();
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    } finally {
                        done.countDown();
                    }
                }).start();
            }

            ready.await();
            start.countDown();
            done.await();

            assertCondition(acceptedCount.get() == 1, "Exactly 1 competing acceptRequest succeeded, got: " + acceptedCount.get());
            assertCondition(rejectedCount.get() == competing.size() - 1, "All other concurrent accepts rejected cleanly");
            assertCondition("Pending".equalsIgnoreCase(bookService.getBookById("BK201").getStatus()),
                    "Book BK201 atomically transitioned to Pending");

            // concurrency test ke baad baseline data wapas reset kar do
            DummyData.resetToDefault(store);
        });

        test("M3-28: CsvImportService: Valid Rows, Duplicate Skip & Line-Numbered Validation Errors", () -> {
            File tempCsv = new File("exports/test_import_books.csv");
            try (BufferedWriter writer = new BufferedWriter(new FileWriter(tempCsv))) {
                writer.write("title,author,isbn,subject,category,semester,edition,condition,price,listingType,preferredExchange,description,sellerId");
                writer.newLine();
                // valid new book
                writer.write("Effective Java,Joshua Bloch,978-0134685991,Java Programming,Computer Science,5,3rd Edition,Like New,590,FOR_SALE,,Best practices for Java,STU101");
                writer.newLine();
                // BK201 ka duplicate (same title + author + seller)
                writer.write("Introduction to Algorithms (CLRS),\"Thomas H. Cormen, Charles E. Leiserson, Ronald L. Rivest\",978-0262033848,Data Structures and Algorithms,Computer Science,3,3rd Edition (MIT Press),Very Good,650,BOTH,,,STU102");
                writer.newLine();
                // galat price (-50) line 4 pe
                writer.write("Bad Price Book,Some Author,978-0134685991,Algorithms,Computer Science,4,1st,Good,-50,FOR_SALE,,Negative price,STU101");
                writer.newLine();
                // adhoori row (kam columns) line 5 pe
                writer.write("OnlyTwoCols,MissingData");
                writer.newLine();
            }

            CsvImportService.ImportResult result = importService.importBooksFromCsv(
                    tempCsv.getPath(), store, studentService.getStudentById("STU101"));
            assertCondition(result.getImportedCount() == 1, "Imported 1 valid book, got: " + result.getImportedCount());
            assertCondition(result.getSkippedDuplicateCount() == 1, "Skipped 1 duplicate, got: " + result.getSkippedDuplicateCount());
            assertCondition(result.getErrorMessages().size() == 2, "Reported 2 validation errors, got: " + result.getErrorMessages().size());
            assertCondition(result.getErrorMessages().get(0).startsWith("Line 4:"), "Included line number for price error");
            assertCondition(result.getErrorMessages().get(1).startsWith("Line 5:"), "Included line number for malformed row");

            for (Book imported : result.getImportedBooks()) {
                bookService.deleteBook(imported.getId(), imported.getSellerId());
            }
            if (tempCsv.exists()) {
                tempCsv.delete();
            }
        });

        test("M3-29: Metadata ID Counter Persistence (saveMetadata / loadMetadata Across Restart)", () -> {
            Student tempStu = studentService.registerStudent(
                    "Riya Kapoor", "riya.k@dtu.ac.in", "+91 98765 11223", "DTU", "IT", 4);
            int expectedNextStu = StudentService.getNextStudentIdNum();
            int expectedNextBk = BookService.getNextBookIdNum();
            store.saveToFiles();

            // restart ke time counter reset simulate kar rahe hain loadFromFiles() se pehle
            StudentService.resetIdCounter();
            BookService.resetIdCounter();
            store.clearAll();

            assertCondition(store.loadFromFiles(), "Loaded saved CSV + metadata files");
            assertCondition(StudentService.getNextStudentIdNum() >= expectedNextStu,
                    "Student ID counter restored from metadata.dat (" + StudentService.getNextStudentIdNum() + " >= " + expectedNextStu + ")");
            assertCondition(BookService.getNextBookIdNum() >= expectedNextBk,
                    "Book ID counter restored from metadata.dat");
            assertCondition(store.getStudent(tempStu.getId()) != null, "Registered student survived restart");

            DummyData.resetToDefault(store);
        });

        testConditionalJdbc("M3-30: Conditional MySQL JDBC DAO CRUD, Transaction & Quiet Fallback Check", () -> {
            boolean reachable = DBConnection.refreshAvailability();
            if (!reachable) {
                assertCondition(!store.isDatabaseConnected(), "Quiet fallback kept DataStore.isDatabaseConnected() == false when MySQL offline");
                return false; // [SKIP] dikhane ke liye
            }

            DBConnection.initializeSchema();
            StudentDAO sDao = new StudentDAO();
            BookDAO bDao = new BookDAO();
            ExchangeRequestDAO rDao = new ExchangeRequestDAO();
            RatingDAO rtDao = new RatingDAO();
            WishlistDAO wDao = new WishlistDAO();
            MessageDAO mDao = new MessageDAO();

            Student testStu = new Student(
                    "STU998", "Jdbc Test", "jdbc.test@dtu.ac.in", "+91 90000 11111",
                    "2026-12-11", "DTU", "CSE", 5);
            Book testBook = new Book(
                    "BK998", "Jdbc Book", "Author", "978-0134685991", "DBMS", "CS", 4, "1st",
                    Condition.GOOD, 300.0, ListingType.FOR_SALE, "", "Test",
                    "STU998", "Jdbc Test", "DTU", 5.0, "Active", "2026-12-11");
            assertCondition(sDao.insert(testStu), "StudentDAO insert");
            assertCondition(bDao.insert(testBook), "BookDAO insert");
            assertCondition(wDao.insert("STU998", "BK998"), "WishlistDAO insert");
            assertCondition(mDao.insert(new Message("MSG998", "STU998", "STU101", "BK998", "Hello JDBC", "2026-12-11 10:00", false)), "MessageDAO insert");
            assertCondition(rtDao.insert(new Rating("REV998", "STU101", "STU998", "Jdbc Test", 5.0, "Great!", "2026-12-11")), "RatingDAO insert");

            ExchangeRequest req = new ExchangeRequest("REQ998", "BK998", "Jdbc Book", 300.0, "STU998", "Jdbc Test",
                    "STU101", "Aarav Sharma", "Purchase", null, "", "2026-12-11", RequestStatus.ACCEPTED, 3, "Txn test");
            assertCondition(rDao.insert(req), "ExchangeRequestDAO insert");
            req.advanceTrackingStep();
            testBook.setStatus("Sold");
            testStu.incrementBooksSold();
            assertCondition(rDao.completeExchangeTransaction(req, testBook, null, testStu, null), "JDBC explicit transaction committed");

            assertCondition("Sold".equals(bDao.findById("BK998").getStatus()), "Book status persisted via transaction");
            assertCondition(sDao.findById("STU998").getBooksSold() == 1, "Seller booksSold persisted via transaction");

            rDao.delete("REQ998");
            rtDao.delete("REV998");
            mDao.delete("MSG998");
            wDao.delete("STU998", "BK998");
            bDao.delete("BK998");
            sDao.delete("STU998");
            return true;
        });

        System.out.println("================================================================================");
        System.out.printf("   MILESTONE 3 VERIFICATION RESULTS: %d PASSED, %d SKIPPED / %d TOTAL%n",
                testsPassed, testsSkipped, totalTests);
        System.out.println("================================================================================");
    }

    @FunctionalInterface
    interface TestRunnable {
        void run() throws Exception;
    }

    @FunctionalInterface
    interface ConditionalTestRunnable {
        boolean run() throws Exception;
    }

    private static void test(String name, TestRunnable runnable) {
        totalTests++;
        try {
            runnable.run();
            testsPassed++;
            System.out.printf(" [PASS] Test %-2d: %s%n", totalTests, name);
        } catch (Throwable t) {
            System.out.printf(" [FAIL] Test %-2d: %s - Error: %s%n", totalTests, name, t.getMessage());
            t.printStackTrace(System.out);
        }
    }

    private static void testConditionalJdbc(String name, ConditionalTestRunnable runnable) {
        totalTests++;
        try {
            boolean executed = runnable.run();
            if (executed) {
                testsPassed++;
                System.out.printf(" [PASS] Test %-2d: %s%n", totalTests, name);
            } else {
                testsSkipped++;
                System.out.printf(" [SKIP] Test %-2d: %s (MySQL offline — quiet CSV fallback active)%n", totalTests, name);
            }
        } catch (Throwable t) {
            System.out.printf(" [FAIL] Test %-2d: %s - Error: %s%n", totalTests, name, t.getMessage());
            t.printStackTrace(System.out);
        }
    }

    private static void assertCondition(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError("Assertion Failed: " + message);
        }
    }
}
