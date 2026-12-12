package com.bookloop;

import com.bookloop.comparator.BookPriceAscendingComparator;
import com.bookloop.comparator.BookPriceDescendingComparator;
import com.bookloop.data.DataStore;
import com.bookloop.data.DummyData;
import com.bookloop.db.DBConnection;
import com.bookloop.exception.*;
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
import com.bookloop.util.GenericPair;
import com.bookloop.util.StringUtils;
import com.bookloop.util.ValidationUtil;

import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.util.*;

// main console app for BookLoop (flat 25-option menu hai sab kuch ek jagah)
public class BookExchangeSystem {

    private final DataStore dataStore;
    private final StudentService studentService;
    private final BookService bookService;
    private final ExchangeService exchangeService;
    private final RatingService ratingService;
    private final WishlistService wishlistService;
    private final MessageService messageService;
    private final StreamService streamService;
    private final BookRecommendationService recommendationService;
    private final ProjectReportService projectReportService;
    private final CsvExportService csvExportService;
    private final CsvImportService csvImportService;
    private final NotificationQueue notificationQueue;
    private final NotificationWorker notificationWorker;
    private final Scanner scanner;
    private AutoSaveManager autoSaveManager;

    // abhi jo student logged in h
    private Student currentStudent;

    public BookExchangeSystem() {
        this.dataStore = DataStore.getInstance();
        this.notificationQueue = new NotificationQueue(64);
        this.dataStore.setNotificationQueue(notificationQueue);
        this.notificationWorker = new NotificationWorker(notificationQueue);

        this.studentService = new StudentService(dataStore);
        this.bookService = new BookService(dataStore);
        this.exchangeService = new ExchangeService(dataStore);
        this.ratingService = new RatingService(dataStore);
        this.wishlistService = new WishlistService(dataStore);
        this.messageService = new MessageService(dataStore);
        this.streamService = new StreamService(dataStore);
        this.recommendationService = new BookRecommendationService(dataStore);
        this.projectReportService = new ProjectReportService(dataStore);
        this.csvExportService = new CsvExportService();
        this.csvImportService = new CsvImportService();
        this.scanner = new Scanner(System.in);

        // MySQL ya CSV files se data load krta h, wrna dummy data dal dega
        DummyData.initialize(dataStore);

        // default student Aarav set rakha h testing ke liye
        this.currentStudent = studentService.getStudentById("STU101");
        if (this.currentStudent == null && !studentService.getAllStudents().isEmpty()) {
            this.currentStudent = studentService.getAllStudents().get(0);
        }

        // background daemon threads start kar rahe hain
        this.notificationWorker.start();
        this.autoSaveManager = new AutoSaveManager(dataStore, 60000);
        this.autoSaveManager.start();
    }

    public static void main(String[] args) {
        BookExchangeSystem app = new BookExchangeSystem();
        app.run();
    }

    public void run() {
        printBanner();

        boolean running = true;
        while (running) {
            printMainMenu();
            int choice = readIntChoice("Enter your choice (1-25): ", 1, 25);

            try {
                switch (choice) {
                    case 1:
                        handleViewAllBooks();
                        break;
                    case 2:
                        handlePaginatedCatalog();
                        break;
                    case 3:
                        handleSearchBooks();
                        break;
                    case 4:
                        handleSortBooks();
                        break;
                    case 5:
                        handleViewBookAndSeller();
                        break;
                    case 6:
                        handleBookRecommendations();
                        break;
                    case 7:
                        handleStreamExplorer();
                        break;
                    case 8:
                        handleAddBookListing();
                        break;
                    case 9:
                        handleUpdateDeleteMyBook();
                        break;
                    case 10:
                        handleWishlist();
                        break;
                    case 11:
                        handleRecentlyViewedAndUndo();
                        break;
                    case 12:
                        handleSendExchangeRequest();
                        break;
                    case 13:
                        handleManageReceivedRequests();
                        break;
                    case 14:
                        handleTrackSentRequests();
                        break;
                    case 15:
                        handleRateSeller();
                        break;
                    case 16:
                        handlePeerMessages();
                        break;
                    case 17:
                        handleRegisterStudent();
                        break;
                    case 18:
                        handleSwitchStudent();
                        break;
                    case 19:
                        handleUpdateProfile();
                        break;
                    case 20:
                        handleProjectAnalytics();
                        break;
                    case 21:
                        handleCsvExports();
                        break;
                    case 22:
                        handleCsvImport();
                        break;
                    case 23:
                        handleThreadMonitorAndLogs();
                        break;
                    case 24:
                        handleSystemTools();
                        break;
                    case 25:
                        handleSaveAndExit();
                        running = false;
                        break;
                    default:
                        System.out.println("Invalid selection. Please choose an option from 1 to 25.");
                }
            } catch (ValidationException e) {
                System.out.println("\n[VALIDATION ERROR] " + e.getMessage());
                if (e.getFieldName() != null) {
                    System.out.println("  Field: '" + e.getFieldName() + "' | Value: \"" + e.getInvalidValue() + "\"");
                }
            } catch (BookNotFoundException e) {
                System.out.println("\n[ERROR] " + e.getMessage() + " (Book ID: " + e.getBookId() + ")");
            } catch (InvalidStudentException e) {
                System.out.println("\n[ERROR] " + e.getMessage());
            } catch (InvalidExchangeRequestException e) {
                System.out.println("\n[ERROR] " + e.getMessage());
            } catch (SecurityException | IllegalStateException e) {
                System.out.println("\n[ERROR] " + e.getMessage());
            } catch (IllegalArgumentException e) {
                System.out.println("\n[ERROR] Invalid input: " + e.getMessage());
            } catch (Exception e) {
                System.out.println("\n[ERROR] Unexpected error: " + e.getMessage());
            }

            if (running) {
                System.out.print("\nPress Enter to return to main menu...");
                scanner.nextLine();
            }
        }
    }

    private void printBanner() {
        System.out.println("================================================================================");
        System.out.println("   ____   ____   ____  _  ___     ____   ____  _____ ");
        System.out.println("  | __ ) / __ \\ / __ \\| |/ / |   / __ \\ / __ \\|  __ \\");
        System.out.println("  |  _ \\| |  | | |  | | ' /| |  | |  | | |  | | |__) |");
        System.out.println("  | |_) | |__| | |__| | . \\| |__| |__| | |__| |  ___/ ");
        System.out.println("  |____/ \\____/ \\____/|_|\\_\\_____\\____/ \\____/|_|     ");
        System.out.println("       STUDENT PEER-TO-PEER ACADEMIC BOOK EXCHANGE (CORE JAVA)");
        System.out.println("              Read More. Spend Less. Exchange Smarter.");
        System.out.println("================================================================================");
    }

    private void printMainMenu() {
        System.out.println("\n--------------------------------------------------------------------------------");
        String persistenceMode = dataStore.isDatabaseConnected() ? "MySQL (Connected)" : "CSV Fallback (Offline)";
        int unread = currentStudent != null ? messageService.getUnreadCount(currentStudent.getId()) : 0;
        System.out.printf("ACTIVE STUDENT: %s (%s) | %s Sem %d | Unread: %d | Storage: %s%n",
                currentStudent != null ? currentStudent.getName() : "None",
                currentStudent != null ? currentStudent.getId() : "N/A",
                currentStudent != null ? currentStudent.getCollege() : "",
                currentStudent != null ? currentStudent.getSemester() : 0,
                unread,
                persistenceMode);
        System.out.println("--------------------------------------------------------------------------------");
        System.out.println(" === BOOK MARKETPLACE & DISCOVERY ===");
        System.out.println(" 1.  Browse All Available Books (Catalog)");
        System.out.println(" 2.  Paginated Catalog Browser (Next / Previous via ListIterator)");
        System.out.println(" 3.  Search Books (Overloaded Search)");
        System.out.println(" 4.  Sort Books (Comparable & Comparator)");
        System.out.println(" 5.  View Book & Seller Details (records Recently Viewed)");
        System.out.println(" 6.  Smart Book Recommendations");
        System.out.println(" 7.  Stream API Explorer & Custom Filters (StreamService + GenericCollectionUtil)");
        System.out.println(" === LISTINGS, WISHLIST & HISTORY ===");
        System.out.println(" 8.  List / Add a Book for Sale or Exchange (notifies Wishlist watchers)");
        System.out.println(" 9.  Manage My Listings (Update Price/Status or Delete)");
        System.out.println(" 10. My Wishlist (Add / View / Remove / Availability Alerts)");
        System.out.println(" 11. Recently Viewed Books (ArrayDeque) & Undo Last Listing Edit (LinkedList)");
        System.out.println(" === TRANSACTIONS & PEER MESSAGING ===");
        System.out.println(" 12. Send Exchange or Purchase Request");
        System.out.println(" 13. Manage Received Requests (PriorityQueue View & Accept/Reject/Advance)");
        System.out.println(" 14. Track Sent Requests & Timeline (+ Iterator.remove() Closed-Request Cleanup)");
        System.out.println(" 15. Rate a Seller (auto-advances Completed Request to Step 5)");
        System.out.println(" 16. Peer Messages (Send Message / View Inbox & Threads)");
        System.out.println(" === ACCOUNT, ANALYTICS, FILES & SYSTEM ===");
        System.out.println(" 17. Register a New Student");
        System.out.println(" 18. Switch Active Student Context");
        System.out.println(" 19. Update My Profile (College / Department / Semester / Phone)");
        System.out.println(" 20. Platform Analytics, 2D Matrix & Sorted Directories (Report + Matrix + TreeSet)");
        System.out.println(" 21. Export System Reports to CSV & Text (CsvExportService + Text Report)");
        System.out.println(" 22. Import Books from CSV (Row-Validated Bulk Import)");
        System.out.println(" 23. Thread Monitor, Alerts & Activity Log (Thread.State, NotificationWorker)");
        System.out.println(" 24. System Tools (StreamTokenizer Demo, MySQL DB Status/Sync & Reset Baseline)");
        System.out.println(" 25. Save & Exit (Persists CSV + Binary Metadata + MySQL + Clean Daemon Shutdown)");
        System.out.println("--------------------------------------------------------------------------------");
    }

    private void handleViewAllBooks() {
        System.out.println("\n=== AVAILABLE TEXTBOOKS IN CATALOG ===");
        List<Book> books = bookService.getAvailableBooks();
        if (books.isEmpty()) {
            System.out.println("No books currently available.");
            return;
        }

        System.out.printf("%-7s | %-32s | %-20s | %-6s | %-7s | %-12s | %-16s%n",
                "ID", "Title", "Author", "Sem", "Price", "Type", "Seller");
        System.out.println("---------------------------------------------------------------------------------------------------------");
        for (Book b : books) {
            System.out.printf("%-7s | %-32s | %-20s | Sem %-2d | Rs.%-5.0f | %-12s | %-16s%n",
                    b.getId(),
                    truncate(b.getTitle(), 32),
                    truncate(b.getAuthor(), 20),
                    b.getSemester(),
                    b.getPrice(),
                    b.getListingType().getDisplayName(),
                    truncate(b.getSellerName(), 16));
        }
        System.out.printf("%nTotal active listings: %d books%n", books.size());
    }

    private void handlePaginatedCatalog() {
        System.out.println("\n=== PAGINATED CATALOG BROWSER (LISTITERATOR) ===");
        List<Book> available = bookService.sortBooksNaturally(bookService.getAvailableBooks());
        if (available.isEmpty()) {
            System.out.println("No books available to browse.");
            return;
        }

        int pageSize = 5;
        GenericCollectionUtil.PagedResult<Book> page1 = GenericCollectionUtil.paginate(available, 1, pageSize);
        System.out.printf("Catalog contains %d active books (%d pages of %d).%n",
                page1.getTotalItems(), page1.getTotalPages(), page1.getPageSize());

        ListIterator<Book> iterator = bookService.getCatalogListIterator(available);
        while (true) {
            System.out.printf("%nCursor Index: %d / %d | Actions: [N] Next Book, [P] Previous Book, [V] Page Summary, [Q] Quit: ",
                    iterator.nextIndex(), available.size());
            String cmd = scanner.nextLine().trim().toLowerCase();
            if ("q".equals(cmd) || cmd.isEmpty()) {
                break;
            } else if ("n".equals(cmd)) {
                if (iterator.hasNext()) {
                    Book b = iterator.next();
                    System.out.println("  >> " + b);
                } else {
                    System.out.println("  [INFO] Reached end of catalog.");
                }
            } else if ("p".equals(cmd)) {
                if (iterator.hasPrevious()) {
                    Book b = iterator.previous();
                    System.out.println("  << " + b);
                } else {
                    System.out.println("  [INFO] At the start of catalog.");
                }
            } else if ("v".equals(cmd)) {
                int targetPage = readIntChoice("Enter page number (1-" + page1.getTotalPages() + "): ",
                        1, page1.getTotalPages());
                GenericCollectionUtil.PagedResult<Book> page =
                        GenericCollectionUtil.paginate(available, targetPage, pageSize);
                displayBookListBrief("Page " + page.getPage() + " of " + page.getTotalPages(), page.getItems());
            } else {
                System.out.println("  Unknown command. Use N, P, V, or Q.");
            }
        }
    }

    private void handleSearchBooks() {
        System.out.println("\n=== SEARCH TEXTBOOKS (OVERLOADED SEARCH) ===");
        System.out.println(" 1. Search by Keyword (Title, Author, Subject, or Description)");
        System.out.println(" 2. Search by Academic Subject & Semester");
        System.out.println(" 3. Filter by Semester (1-8)");
        System.out.println(" 4. Filter by Author Name");
        System.out.println(" 5. Filter by Academic Subject");

        int mode = readIntChoice("Choose search method (1-5): ", 1, 5);
        List<Book> results;

        switch (mode) {
            case 1:
                System.out.print("Enter search keyword (e.g., 'Algorithms', 'Tanenbaum', 'Database'): ");
                String kw = scanner.nextLine().trim();
                StringUtils.appendSearchToHistory(kw);
                results = bookService.searchBooks(kw);
                break;
            case 2:
                System.out.print("Enter Subject name: ");
                String subj = scanner.nextLine().trim();
                int sem = readIntChoice("Enter Semester (1-8): ", 1, 8);
                results = bookService.searchBooks(subj, sem);
                break;
            case 3:
                int s = readIntChoice("Enter Semester to filter (1-8): ", 1, 8);
                results = bookService.searchBooksBySemester(s);
                break;
            case 4:
                System.out.print("Enter Author name: ");
                String auth = scanner.nextLine().trim();
                results = bookService.searchBooksByAuthor(auth);
                break;
            case 5:
                System.out.print("Enter Subject: ");
                String sub = scanner.nextLine().trim();
                results = bookService.searchBooksBySubject(sub);
                break;
            default:
                results = bookService.getAllBooks();
        }

        displayBookListBrief("Search Results", results);
    }

    private void handleSortBooks() {
        System.out.println("\n=== SORT BOOKS (COMPARABLE & COMPARATOR) ===");
        System.out.println(" 1. Natural Sort via Comparable<Book> (Title A to Z)");
        System.out.println(" 2. Custom Sort: Author Name Alphabetical (A to Z)");
        System.out.println(" 3. Custom Sort: Price (Low to High)");
        System.out.println(" 4. Custom Sort: Price (High to Low)");

        int choice = readIntChoice("Select sorting option (1-4): ", 1, 4);
        List<Book> active = bookService.getAvailableBooks();
        List<Book> sorted;

        switch (choice) {
            case 1:
                sorted = bookService.sortBooksNaturally(active);
                displayBookListBrief("Sorted Naturally by Title (A to Z) [Comparable<Book>]", sorted);
                break;
            case 2:
                sorted = bookService.sortByAuthor(active);
                displayBookListBrief("Sorted by Author (A to Z) [BookAuthorComparator]", sorted);
                break;
            case 3:
                sorted = bookService.sortByPriceLowToHigh(active);
                displayBookListBrief("Sorted by Price (Low to High) [BookPriceAscendingComparator]", sorted);
                break;
            case 4:
                sorted = bookService.sortByPriceHighToLow(active);
                displayBookListBrief("Sorted by Price (High to Low) [BookPriceDescendingComparator]", sorted);
                break;
            default:
                break;
        }
    }

    private void handleViewBookAndSeller() throws BookNotFoundException {
        System.out.println("\n=== VIEW BOOK & SELLER DETAILS ===");
        System.out.print("Enter Book ID (e.g. BK201, BK205): ");
        String id = scanner.nextLine().trim();

        Book book = bookService.getBookById(id);
        if (book == null) {
            throw new BookNotFoundException(id);
        }

        if (currentStudent != null) {
            bookService.recordRecentlyViewed(currentStudent.getId(), book.getId());
        }

        book.displayDetails();

        Student seller = studentService.getStudentById(book.getSellerId());
        if (seller != null) {
            System.out.println("\n--- SELLER INFORMATION ---");
            seller.displayProfile();

            List<Rating> reviews = ratingService.getReviewsForSeller(seller.getId());
            if (!reviews.isEmpty()) {
                System.out.println("Recent Peer Reviews for " + seller.getName() + ":");
                for (Rating r : reviews) {
                    r.displayDetails();
                }
            } else {
                System.out.println("No reviews written for this seller yet.");
            }
        }
    }

    private void handleBookRecommendations() {
        System.out.println("\n=== SMART BOOK RECOMMENDATIONS (STREAM API) ===");
        System.out.println(" 1. Personalized Recommendations for Current Student (" +
                (currentStudent != null ? currentStudent.getName() + " - Sem " + currentStudent.getSemester() : "No active student") + ")");
        System.out.println(" 2. Filter Recommendations by Semester");
        System.out.println(" 3. Filter Recommendations by Academic Subject");
        System.out.println(" 4. Filter Recommendations by Budget / Price Range");
        System.out.println(" 5. Back to Main Menu");

        int choice = readIntChoice("Choose recommendation view (1-5): ", 1, 5);

        switch (choice) {
            case 1: {
                if (currentStudent == null) {
                    System.out.println("[INFO] Please select an active student first.");
                    break;
                }
                List<Book> recs = recommendationService.recommendForStudent(currentStudent, 8);
                displayRecommendations("Personalized Recommendations for " + currentStudent.getName(), recs, currentStudent);
                break;
            }
            case 2: {
                int targetSem = readIntChoice("Enter Target Semester (1-8): ", 1, 8);
                String excludeId = (currentStudent != null) ? currentStudent.getId() : null;
                List<Book> recs = recommendationService.recommendBySemester(targetSem, excludeId);
                displayRecommendations("Recommended Textbooks for Semester " + targetSem, recs, currentStudent);
                break;
            }
            case 3: {
                System.out.print("Enter Subject keyword (e.g., 'Operating Systems', 'Algorithms'): ");
                String subj = scanner.nextLine().trim();
                String excludeId = (currentStudent != null) ? currentStudent.getId() : null;
                List<Book> recs = recommendationService.recommendBySubjects(Collections.singletonList(subj), excludeId);
                displayRecommendations("Recommendations for Subject: " + subj, recs, currentStudent);
                break;
            }
            case 4: {
                double minPrice = readDouble("Enter Minimum Price in Rs.: ", 0.0, 50000.0);
                double maxPrice = readDouble("Enter Maximum Price in Rs.: ", minPrice, 50000.0);
                String excludeId = (currentStudent != null) ? currentStudent.getId() : null;
                List<Book> recs = recommendationService.recommendByPriceRange(minPrice, maxPrice, excludeId);
                displayRecommendations(String.format("Budget Recommendations (Rs. %.0f - Rs. %.0f)", minPrice, maxPrice), recs, currentStudent);
                break;
            }
            case 5:
            default:
                break;
        }
    }

    private void handleStreamExplorer() {
        System.out.println("\n=== STREAM API EXPLORER & GENERIC COLLECTION FILTERS ===");
        System.out.println(" 1. Full Stream Pipeline & Functional Interfaces Demo");
        System.out.println(" 2. Custom Price Range & Listing Type Filter (Streams)");
        System.out.println(" 3. Bounded Generics Filter, Min/Max Price & Displayable Print");
        System.out.println(" 4. Top Expensive Books & Highly Rated Sellers");
        System.out.println(" 5. Filter Exchange Requests by Status");
        System.out.println(" 6. Back");

        int choice = readIntChoice("Choose option (1-6): ", 1, 6);
        switch (choice) {
            case 1:
                streamService.demonstrateFunctionalInterfaces();
                streamService.demonstrateFullStreamPipeline();
                break;
            case 2: {
                double minP = readDouble("Min price (Rs.): ", 0.0, 50000.0);
                double maxP = readDouble("Max price (Rs.): ", minP, 50000.0);
                List<Book> inRange = streamService.findBooksInPriceRange(minP, maxP);
                displayBookListBrief(String.format("Books in Price Range Rs.%.0f - Rs.%.0f", minP, maxP), inRange);
                break;
            }
            case 3: {
                List<Book> active = bookService.getAvailableBooks();
                double ceiling = readDouble("Maximum budget for Generic Predicate filter (Rs.): ", 0.0, 50000.0);
                List<Book> affordable = GenericCollectionUtil.filterByPredicate(active, b -> b.getPrice() <= ceiling);
                displayBookListBrief(
                        "Filtered via GenericCollectionUtil.filterByPredicate (<= Rs." + (int) ceiling + ")",
                        affordable);
                GenericCollectionUtil.findMin(active, new BookPriceAscendingComparator())
                        .ifPresent(b -> System.out.println("Cheapest Book (findMin): " + b));
                GenericCollectionUtil.findMax(active, new BookPriceDescendingComparator().reversed())
                        .ifPresent(b -> System.out.println("Most Expensive (findMax): " + b));
                if (!affordable.isEmpty()) {
                    System.out.println("\nDisplaying top match via GenericCollectionUtil.displayAll(? extends Displayable):");
                    GenericCollectionUtil.displayAll(Collections.singletonList(affordable.get(0)));
                }
                break;
            }
            case 4: {
                int topN = readIntChoice("How many top expensive books to show (1-10): ", 1, 10);
                displayBookListBrief("Top " + topN + " Expensive Books", streamService.getTopExpensiveBooks(topN));
                System.out.println("\nHighly Rated Sellers (>= 4.7★):");
                for (GenericPair<String, Double> pair : streamService.getHighlyRatedSellers(4.7)) {
                    System.out.printf("  • %-45s : %.1f★%n", pair.getKey(), pair.getValue());
                }
                break;
            }
            case 5: {
                System.out.println("1. PENDING  2. ACCEPTED  3. COMPLETED  4. REJECTED  5. CANCELLED");
                int st = readIntChoice("Select status (1-5): ", 1, 5);
                RequestStatus status = RequestStatus.values()[st - 1];
                List<ExchangeRequest> list = streamService.getRequestsByStatus(status);
                System.out.println("\nRequests with status " + status.getDisplayName() + ": " + list.size());
                for (ExchangeRequest r : list) {
                    System.out.println("  " + r);
                }
                break;
            }
            default:
                break;
        }
    }

    private void displayRecommendations(String title, List<Book> books, Student student) {
        System.out.println("\n------------------------------------------------------------------------------------------------------------------");
        System.out.printf("  %s (%d books found)%n", title, books.size());
        System.out.println("------------------------------------------------------------------------------------------------------------------");
        if (books.isEmpty()) {
            System.out.println("  No matching recommendations found for the selected criteria.");
            return;
        }
        System.out.printf("  %-7s | %-30s | %-18s | %-6s | %-7s | %-14s | %-10s%n",
                "ID", "Title", "Author", "Sem", "Price", "Seller Rep", "Condition");
        System.out.println("  --------+--------------------------------+--------------------+--------+---------+----------------+-----------");
        for (Book b : books) {
            System.out.printf("  %-7s | %-30s | %-18s | Sem %-2d | Rs.%-4.0f | %4.1f★ (%-5s) | %-10s%n",
                    b.getId(),
                    truncate(b.getTitle(), 30),
                    truncate(b.getAuthor(), 18),
                    b.getSemester(),
                    b.getPrice(),
                    b.getSellerRating(),
                    truncate(b.getSellerName(), 5),
                    b.getCondition().getDisplayName());
            String reason = recommendationService.getRecommendationReason(b, student);
            System.out.println("          ↳ Why recommended: " + reason);
        }
        System.out.println("------------------------------------------------------------------------------------------------------------------");
    }

    private void handleAddBookListing() throws ValidationException {
        System.out.println("\n=== LIST A BOOK FOR SALE OR EXCHANGE ===");
        if (currentStudent == null) {
            System.out.println("[ERROR] Please register or switch to an active student first.");
            return;
        }

        System.out.println("Listing book as seller: " + currentStudent.getName() + " (" + currentStudent.getCollege() + ")");

        System.out.print("Enter Book Title: ");
        String title = scanner.nextLine().trim();

        System.out.print("Enter Author(s): ");
        String author = scanner.nextLine().trim();

        System.out.print("Enter ISBN (or press Enter for N/A): ");
        String isbn = scanner.nextLine().trim();
        isbn = StringUtils.formatISBN(isbn.isEmpty() ? "N/A" : isbn);

        System.out.print("Enter Academic Subject (e.g. Data Structures, Operating Systems): ");
        String subject = scanner.nextLine().trim();

        System.out.print("Enter Department Category (e.g. Computer Science, Electronics): ");
        String category = scanner.nextLine().trim();

        int semester = readIntChoice("Enter Target Semester (1-8): ", 1, 8);

        System.out.print("Enter Book Edition: ");
        String edition = scanner.nextLine().trim();

        System.out.println("Select Condition:");
        System.out.println(" 1. Like New   2. Very Good   3. Good   4. Fair");
        int condChoice = readIntChoice("Condition (1-4): ", 1, 4);
        Condition condition = Condition.values()[condChoice - 1];

        System.out.println("Select Listing Modality:");
        System.out.println(" 1. For Sale   2. For Exchange   3. Both (Sale / Exchange)");
        int typeChoice = readIntChoice("Listing Type (1-3): ", 1, 3);
        ListingType listingType = (typeChoice == 1) ? ListingType.FOR_SALE :
                (typeChoice == 2) ? ListingType.FOR_EXCHANGE : ListingType.BOTH;

        double price = 0.0;
        if (listingType != ListingType.FOR_EXCHANGE) {
            price = readDouble("Enter Price in Rs.: ", 0.0, 50000.0);
        }

        String preferredExchange = "";
        if (listingType != ListingType.FOR_SALE) {
            System.out.print("Enter Preferred Books for Exchange (e.g., 'CLRS algorithms or Sipser TOC'): ");
            preferredExchange = scanner.nextLine().trim();
        }

        System.out.print("Enter Description & Notes: ");
        String desc = scanner.nextLine().trim();

        Book added = bookService.addBook(
                title, author, isbn, subject, category, semester, edition,
                condition, price, listingType, preferredExchange, desc, currentStudent
        );

        System.out.println("\n[SUCCESS] Book listed successfully on BookLoop! Wishlist watchers notified asynchronously.");
        added.displayDetails();
    }

    private void handleUpdateDeleteMyBook() {
        System.out.println("\n=== MANAGE PERSONAL BOOK LISTINGS ===");
        if (currentStudent == null) return;

        List<Book> myBooks = bookService.getBooksBySeller(currentStudent.getId());
        if (myBooks.isEmpty()) {
            System.out.println("You have no active or historical listings under ID: " + currentStudent.getId());
            return;
        }

        System.out.println("Your Current Listings:");
        for (int i = 0; i < myBooks.size(); i++) {
            Book b = myBooks.get(i);
            System.out.printf("  %d. [%s] \"%s\" | Rs.%.0f | %s | Status: %s%n",
                    (i + 1), b.getId(), b.getTitle(), b.getPrice(),
                    b.getListingType().getDisplayName(), b.getStatus());
        }

        int bookIndex = readIntChoice("Select book to manage (1-" + myBooks.size() + "): ", 1, myBooks.size());
        Book selected = myBooks.get(bookIndex - 1);

        System.out.println("\nSelected Book: " + selected.getTitle());
        System.out.println(" 1. Update Price");
        System.out.println(" 2. Update Status (Active / Sold / Exchanged)");
        System.out.println(" 3. Delete Listing from Catalog");
        System.out.println(" 4. Back");

        int action = readIntChoice("Choose action (1-4): ", 1, 4);
        switch (action) {
            case 1:
                double newPrice = readDouble("Enter new Price in Rs.: ", 0.0, 50000.0);
                bookService.updateBookDetails(selected.getId(), null, null, newPrice, null, null, null);
                System.out.println("[SUCCESS] Price updated to Rs." + newPrice);
                break;
            case 2:
                System.out.println("1. Active  2. Sold  3. Exchanged");
                int st = readIntChoice("Select new status (1-3): ", 1, 3);
                String newStatus = (st == 1) ? "Active" : (st == 2) ? "Sold" : "Exchanged";
                bookService.updateBookDetails(selected.getId(), null, null, -1, null, null, newStatus);
                System.out.println("[SUCCESS] Status updated to: " + newStatus);
                break;
            case 3:
                System.out.print("Are you sure you want to permanently delete this listing? (y/n): ");
                String conf = scanner.nextLine().trim();
                if (conf.equalsIgnoreCase("y") || conf.equalsIgnoreCase("yes")) {
                    bookService.deleteBook(selected.getId(), currentStudent.getId());
                    System.out.println("[SUCCESS] Book listing [" + selected.getId() + "] deleted successfully.");
                } else {
                    System.out.println("[CANCELLED] Deletion cancelled.");
                }
                break;
            default:
                break;
        }
    }

    private void handleWishlist() {
        System.out.println("\n=== MY WISHLIST & AVAILABILITY ALERTS ===");
        if (currentStudent == null) return;

        List<Book> wishlistBooks = wishlistService.getWishlistBooks(currentStudent.getId());
        if (wishlistBooks.isEmpty()) {
            System.out.println("Your wishlist is currently empty.");
        } else {
            displayBookListBrief("Saved Wishlist Books for " + currentStudent.getName(), wishlistBooks);
        }

        List<String> alerts = notificationWorker.getAlertsForStudent(currentStudent.getId());
        if (!alerts.isEmpty()) {
            System.out.println("\nRecent Wishlist / Availability Alerts:");
            for (int i = 0; i < Math.min(5, alerts.size()); i++) {
                System.out.println("  • " + alerts.get(i));
            }
        }

        System.out.println("\nActions: 1. Add Book to Wishlist  2. Remove Book from Wishlist  3. Back");
        int action = readIntChoice("Choose action (1-3): ", 1, 3);
        if (action == 1) {
            System.out.print("Enter Book ID to add (e.g. BK202): ");
            String bookId = scanner.nextLine().trim();
            boolean added = wishlistService.addToWishlist(currentStudent.getId(), bookId);
            System.out.println(added ? "[SUCCESS] Added to wishlist." : "[INFO] Book was already in your wishlist.");
        } else if (action == 2) {
            System.out.print("Enter Book ID to remove: ");
            String bookId = scanner.nextLine().trim();
            boolean removed = wishlistService.removeFromWishlist(currentStudent.getId(), bookId);
            System.out.println(removed ? "[SUCCESS] Removed from wishlist." : "[INFO] Book was not in your wishlist.");
        }
    }

    private void handleRecentlyViewedAndUndo() {
        System.out.println("\n=== RECENTLY VIEWED BOOKS (ARRAYDEQUE) & UNDO EDIT (LINKEDLIST) ===");
        if (currentStudent == null) return;

        List<Book> recent = bookService.getRecentlyViewedBooks(currentStudent.getId());
        if (recent.isEmpty()) {
            System.out.println("You have not viewed any book details in this session yet (use Option 5).");
        } else {
            displayBookListBrief("Recently Viewed by " + currentStudent.getName() + " (MRU order, max 5)", recent);
        }

        List<Book> myBooks = bookService.getBooksBySeller(currentStudent.getId());
        if (myBooks.isEmpty()) {
            return;
        }
        System.out.print("\nWould you like to undo the last edit on one of your listings? (y/n): ");
        String ans = scanner.nextLine().trim();
        if (!"y".equalsIgnoreCase(ans) && !"yes".equalsIgnoreCase(ans)) {
            return;
        }
        for (int i = 0; i < myBooks.size(); i++) {
            Book b = myBooks.get(i);
            System.out.printf("  %d. [%s] \"%s\" (Rs.%.0f, %s)%n",
                    (i + 1), b.getId(), b.getTitle(), b.getPrice(), b.getStatus());
        }
        int idx = readIntChoice("Select listing to undo (1-" + myBooks.size() + "): ", 1, myBooks.size());
        Book chosen = myBooks.get(idx - 1);
        boolean reverted = bookService.undoLastBookUpdate(chosen.getId(), currentStudent.getId());
        if (reverted) {
            System.out.println("[SUCCESS] Reverted last update on [" + chosen.getId() + "]: " + bookService.getBookById(chosen.getId()));
        } else {
            System.out.println("[INFO] No prior edit snapshots found on undo stack for [" + chosen.getId() + "].");
        }
    }

    private void handleSendExchangeRequest() throws BookNotFoundException, InvalidExchangeRequestException {
        System.out.println("\n=== SEND EXCHANGE OR PURCHASE REQUEST ===");
        if (currentStudent == null) return;

        System.out.print("Enter the Book ID you want to acquire (e.g. BK201, BK202): ");
        String bookId = scanner.nextLine().trim();

        Book targetBook = bookService.getBookById(bookId);
        if (targetBook == null) {
            throw new BookNotFoundException(bookId);
        }

        if (targetBook.getSellerId().equalsIgnoreCase(currentStudent.getId())) {
            throw new InvalidExchangeRequestException("SELF_TRADE",
                    "You cannot send an exchange or purchase request for your own listed book.");
        }

        System.out.println("\nTarget Book Details:");
        System.out.printf("  Title:  \"%s\" by %s%n", targetBook.getTitle(), targetBook.getAuthor());
        System.out.printf("  Price:  Rs.%.0f | Mode: %s%n", targetBook.getPrice(), targetBook.getListingType().getDisplayName());
        System.out.printf("  Seller: %s (%s)%n", targetBook.getSellerName(), targetBook.getSellerCollege());

        System.out.println("\nRequest Type:");
        System.out.println(" 1. Purchase Request");
        System.out.println(" 2. Book Exchange Request");
        int typeChoice = readIntChoice("Choose type (1-2): ", 1, 2);
        String reqType = (typeChoice == 1) ? "Purchase" : "Exchange";

        String offeredBookId = null;
        if ("Exchange".equals(reqType)) {
            List<Book> myBooks = bookService.getBooksBySeller(currentStudent.getId());
            if (myBooks.isEmpty()) {
                System.out.println("\n[NOTE] You need at least one listed book to propose a 1-to-1 book exchange.");
                System.out.println("Please list a book first (Option 8), or send a Purchase request instead.");
                return;
            }
            System.out.println("\nSelect one of your listed books to offer in exchange:");
            for (int i = 0; i < myBooks.size(); i++) {
                System.out.printf("  %d. [%s] \"%s\"%n", (i + 1), myBooks.get(i).getId(), myBooks.get(i).getTitle());
            }
            int offIdx = readIntChoice("Select book to offer (1-" + myBooks.size() + "): ", 1, myBooks.size());
            offeredBookId = myBooks.get(offIdx - 1).getId();
        }

        System.out.print("Enter message or meeting preference (e.g., 'Can meet at DTU library'): ");
        String notes = scanner.nextLine().trim();

        ExchangeRequest req = exchangeService.createRequest(bookId, currentStudent, reqType, offeredBookId, notes);
        System.out.println("\n[SUCCESS] Request successfully sent to seller!");
        req.displayDetails();
    }

    private void handleManageReceivedRequests() {
        System.out.println("\n=== MANAGE RECEIVED REQUESTS (SELLER VIEW) ===");
        if (currentStudent == null) return;

        List<ExchangeRequest> priorityPending = exchangeService.getPriorityPendingRequests(currentStudent.getId());
        if (!priorityPending.isEmpty()) {
            System.out.println("\n[PriorityQueue Ranking] Pending Requests (Exchange first, highest requester rating):");
            for (int i = 0; i < priorityPending.size(); i++) {
                ExchangeRequest r = priorityPending.get(i);
                Student reqStu = studentService.getStudentById(r.getRequesterId());
                double rep = reqStu != null ? reqStu.getRating() : 0.0;
                System.out.printf("  #%d [%s] %s | \"%s\" | From: %s (%.1f★)%n",
                        (i + 1), r.getId(), r.getRequestType(), r.getBookTitle(), r.getRequesterName(), rep);
            }
        }

        List<ExchangeRequest> received = exchangeService.getReceivedRequests(currentStudent.getId());
        if (received.isEmpty()) {
            System.out.println("No incoming purchase or exchange requests received for " + currentStudent.getName());
            return;
        }

        System.out.println("\nAll Incoming Requests for your books:");
        for (int i = 0; i < received.size(); i++) {
            ExchangeRequest r = received.get(i);
            System.out.printf("  %d. [%s] %s from %s for \"%s\" | Status: %s (%s)%n",
                    (i + 1), r.getId(), r.getRequestType(), r.getRequesterName(),
                    r.getBookTitle(), r.getStatus().getDisplayName(), r.getTrackingStepDescription());
        }

        int reqIdx = readIntChoice("Select request to process (1-" + received.size() + "): ", 1, received.size());
        ExchangeRequest selected = received.get(reqIdx - 1);

        selected.displayDetails();

        System.out.println("\nAvailable Actions:");
        System.out.println(" 1. Accept Request");
        System.out.println(" 2. Reject Request");
        System.out.println(" 3. Advance Tracking Stage (e.g., Contact Established -> Completed)");
        System.out.println(" 4. Back");

        int act = readIntChoice("Action (1-4): ", 1, 4);
        switch (act) {
            case 1:
                exchangeService.acceptRequest(selected.getId(), currentStudent.getId());
                System.out.println("[SUCCESS] Request accepted! Book marked as Pending. Requester notified.");
                break;
            case 2:
                exchangeService.rejectRequest(selected.getId(), currentStudent.getId());
                System.out.println("[SUCCESS] Request marked as Rejected.");
                break;
            case 3:
                boolean adv = exchangeService.advanceStage(selected.getId());
                if (adv) {
                    System.out.println("[SUCCESS] Transaction progress advanced to: " + selected.getTrackingStepDescription());
                } else {
                    System.out.println("[INFO] Request has already reached final stage or is cancelled/rejected.");
                }
                break;
            default:
                break;
        }
    }

    private void handleTrackSentRequests() {
        System.out.println("\n=== TRACK SENT REQUESTS & TRANSACTION HISTORY ===");
        if (currentStudent == null) return;

        List<ExchangeRequest> sent = exchangeService.getSentRequests(currentStudent.getId());
        if (sent.isEmpty()) {
            System.out.println("You have not sent any requests yet.");
        } else {
            System.out.println("Requests Sent by You:");
            for (int i = 0; i < sent.size(); i++) {
                ExchangeRequest r = sent.get(i);
                System.out.printf("  %d. [%s] %s for \"%s\" to %s | Status: %s | Progress: %s%n",
                        (i + 1), r.getId(), r.getRequestType(), r.getBookTitle(),
                        r.getSellerName(), r.getStatus().getDisplayName(), r.getTrackingStepDescription());
            }
        }

        System.out.println("\nOptions: 1. Inspect / Cancel a Sent Request  2. Purge Closed (Rejected/Cancelled) Requests  3. Back");
        int opt = readIntChoice("Choose option (1-3): ", 1, 3);
        if (opt == 2) {
            int purged = exchangeService.purgeClosedRequests(currentStudent.getId());
            System.out.println("[SUCCESS] Purged " + purged + " closed request(s) via Iterator.remove().");
            return;
        } else if (opt != 1 || sent.isEmpty()) {
            return;
        }

        int sel = readIntChoice("Select request (1-" + sent.size() + "): ", 1, sent.size());
        ExchangeRequest req = sent.get(sel - 1);
        req.displayDetails();
        printTimeline(req.getTrackingStep());

        if (req.getStatus() == RequestStatus.PENDING || req.getStatus() == RequestStatus.ACCEPTED) {
            System.out.print("Do you wish to cancel this request? (y/n): ");
            String ans = scanner.nextLine().trim();
            if (ans.equalsIgnoreCase("y") || ans.equalsIgnoreCase("yes")) {
                exchangeService.cancelRequest(req.getId(), currentStudent.getId());
                System.out.println("[SUCCESS] Request has been cancelled.");
            }
        }
    }

    private void printTimeline(int currentStep) {
        System.out.println("\n--- VISUAL EXCHANGE PROGRESS TIMELINE ---");
        String[] steps = {
                "1. Request Sent",
                "2. Request Accepted",
                "3. Contact Established",
                "4. Exchange Completed",
                "5. Review Submitted"
        };
        for (int i = 0; i < steps.length; i++) {
            int stepNum = i + 1;
            String symbol = (stepNum < currentStep) ? "[✔ DONE]" :
                    (stepNum == currentStep) ? "[➤ ACTIVE]" : "[  PENDING ]";
            System.out.printf("  %-13s %s%n", symbol, steps[i]);
        }
        System.out.println("----------------------------------------");
    }

    private void handleRateSeller() throws ValidationException {
        System.out.println("\n=== RATE A SELLER (PEER REVIEWS) ===");
        if (currentStudent == null) return;

        List<ExchangeRequest> reviewable = new ArrayList<>();
        for (ExchangeRequest r : exchangeService.getSentRequests(currentStudent.getId())) {
            if (r.getStatus() == RequestStatus.COMPLETED && r.getTrackingStep() == ExchangeRequest.STEP_COMPLETED) {
                reviewable.add(r);
            }
        }

        String linkedRequestId = null;
        String sellerId;
        if (!reviewable.isEmpty()) {
            System.out.println("Completed Transactions Awaiting Your Review (Step 4/5):");
            for (int i = 0; i < reviewable.size(); i++) {
                ExchangeRequest r = reviewable.get(i);
                System.out.printf("  %d. [%s] \"%s\" from Seller %s (%s)%n",
                        (i + 1), r.getId(), r.getBookTitle(), r.getSellerName(), r.getSellerId());
            }
            System.out.println("  0. Enter Seller ID manually");
            int sel = readIntChoice(
                    "Select transaction to review (0-" + reviewable.size() + "): ",
                    0, reviewable.size());
            if (sel > 0) {
                ExchangeRequest chosen = reviewable.get(sel - 1);
                linkedRequestId = chosen.getId();
                sellerId = chosen.getSellerId();
            } else {
                System.out.print("Enter the Seller ID to rate (e.g. STU102, STU103): ");
                sellerId = scanner.nextLine().trim();
            }
        } else {
            System.out.print("Enter the Seller ID to rate (e.g. STU102, STU103): ");
            sellerId = scanner.nextLine().trim();
        }

        Student seller = studentService.getStudentById(sellerId);
        if (seller == null) {
            System.out.println("[ERROR] Seller not found with ID: " + sellerId);
            return;
        }

        if (seller.getId().equalsIgnoreCase(currentStudent.getId())) {
            throw new ValidationException("selfRating", sellerId, "Students cannot submit a peer rating for themselves.");
        }

        System.out.printf("Rating Seller: %s (%s)%n", seller.getName(), seller.getCollege());
        double stars = readDouble("Enter Rating in Stars (1.0 to 5.0): ", 1.0, 5.0);

        System.out.print("Enter Written Review / Feedback: ");
        String comment = scanner.nextLine().trim();

        ratingService.rateSeller(sellerId, currentStudent, stars, comment, linkedRequestId);
        System.out.println("\n[SUCCESS] Review submitted successfully!");
        if (linkedRequestId != null) {
            ExchangeRequest updated = exchangeService.getRequestById(linkedRequestId);
            if (updated != null) {
                System.out.println("Transaction [" + linkedRequestId + "] advanced to: " + updated.getTrackingStepDescription());
            }
        }
        System.out.printf("Updated Seller Rep: %.1f ★ (%d total reviews)%n",
                seller.getRating(), seller.getReviewCount());
    }

    private void handlePeerMessages() {
        System.out.println("\n=== PEER MESSAGES (INBOX & THREADS) ===");
        if (currentStudent == null) return;

        int unread = messageService.getUnreadCount(currentStudent.getId());
        System.out.printf("Logged in as %s (%s) | Unread messages: %d%n",
                currentStudent.getName(), currentStudent.getId(), unread);
        System.out.println(" 1. View Inbox");
        System.out.println(" 2. View Conversation Thread with a Peer (and mark read)");
        System.out.println(" 3. Send New Peer Message");
        System.out.println(" 4. Back");

        int action = readIntChoice("Choose option (1-4): ", 1, 4);
        switch (action) {
            case 1: {
                List<Message> inbox = messageService.getInboxForStudent(currentStudent.getId());
                if (inbox.isEmpty()) {
                    System.out.println("Your inbox is empty.");
                } else {
                    for (Message m : inbox) {
                        m.displayDetails();
                    }
                }
                break;
            }
            case 2: {
                System.out.print("Enter peer Student ID (e.g. STU103, STU104): ");
                String peerId = scanner.nextLine().trim();
                List<Message> thread = messageService.getConversation(currentStudent.getId(), peerId);
                if (thread.isEmpty()) {
                    System.out.println("No messages found between " + currentStudent.getId() + " and " + peerId);
                } else {
                    for (Message m : thread) {
                        m.displayDetails();
                    }
                    int marked = messageService.markConversationRead(currentStudent.getId(), peerId);
                    if (marked > 0) {
                        System.out.println("[INFO] Marked " + marked + " message(s) as read.");
                    }
                }
                break;
            }
            case 3: {
                System.out.print("Enter Recipient Student ID (e.g. STU102): ");
                String receiverId = scanner.nextLine().trim();
                System.out.print("Enter Book ID reference (or press Enter to skip): ");
                String bookId = scanner.nextLine().trim();
                System.out.print("Enter Message text: ");
                String text = scanner.nextLine().trim();
                Message sent = messageService.sendMessage(currentStudent.getId(), receiverId, bookId, text);
                System.out.println("[SUCCESS] Message sent:");
                sent.displayDetails();
                break;
            }
            default:
                break;
        }
    }

    private void handleRegisterStudent() throws InvalidStudentException {
        System.out.println("\n=== REGISTER A NEW STUDENT ===");
        System.out.print("Enter Student Full Name: ");
        String name = scanner.nextLine().trim();

        if (name.isEmpty()) {
            throw new InvalidStudentException("", "Student name cannot be empty.");
        }

        System.out.print("Enter College Email (e.g. name@college.ac.in): ");
        String email = scanner.nextLine().trim();

        System.out.print("Enter Contact Phone (+91 XXXXX XXXXX): ");
        String phone = scanner.nextLine().trim();

        System.out.print("Enter College / University Name: ");
        String college = scanner.nextLine().trim();

        System.out.print("Enter Academic Department (e.g. CSE, ECE, Mechanical): ");
        String department = scanner.nextLine().trim();

        int semester = readIntChoice("Enter Current Semester (1-8): ", 1, 8);

        Student created = studentService.registerStudent(name, email, phone, college, department, semester);
        if (created != null) {
            System.out.println("\n[SUCCESS] Student registered successfully!");
            created.displayProfile();

            System.out.print("Would you like to switch to this student profile now? (y/n): ");
            String ans = scanner.nextLine().trim();
            if (ans.equalsIgnoreCase("y") || ans.equalsIgnoreCase("yes")) {
                this.currentStudent = created;
                System.out.println("[INFO] Active student context switched to: " + created.getName());
            }
        }
    }

    private void handleSwitchStudent() {
        System.out.println("\n=== SWITCH ACTIVE STUDENT CONTEXT ===");
        List<Student> students = studentService.getAllStudents();
        System.out.println("Registered Students in System:");
        for (int i = 0; i < students.size(); i++) {
            Student s = students.get(i);
            String marker = (currentStudent != null && currentStudent.getId().equals(s.getId())) ? " [CURRENT]" : "";
            System.out.printf("  %d. [%s] %-18s | %-20s | Sem %d%s%n",
                    (i + 1), s.getId(), s.getName(), s.getCollege(), s.getSemester(), marker);
        }

        int choice = readIntChoice("Select student number to activate: ", 1, students.size());
        this.currentStudent = students.get(choice - 1);
        System.out.println("\n[SUCCESS] You are now acting as: " + currentStudent.getName() + " (" + currentStudent.getId() + ")");
    }

    private void handleUpdateProfile() {
        System.out.println("\n=== UPDATE MY STUDENT PROFILE ===");
        if (currentStudent == null) return;

        currentStudent.displayProfile();
        System.out.print("Enter College (leave blank to keep \"" + currentStudent.getCollege() + "\"): ");
        String college = scanner.nextLine().trim();
        if (college.isEmpty()) college = currentStudent.getCollege();

        System.out.print("Enter Department (leave blank to keep \"" + currentStudent.getDepartment() + "\"): ");
        String department = scanner.nextLine().trim();
        if (department.isEmpty()) department = currentStudent.getDepartment();

        System.out.print("Enter Semester 1-8 (leave blank to keep " + currentStudent.getSemester() + "): ");
        String semInput = scanner.nextLine().trim();
        int semester = semInput.isEmpty()
                ? currentStudent.getSemester()
                : ValidationUtil.validateAndParseSemester(semInput);

        System.out.print("Enter Phone (leave blank to keep \"" + currentStudent.getPhone() + "\"): ");
        String phone = scanner.nextLine().trim();
        if (phone.isEmpty()) phone = currentStudent.getPhone();

        Student updated = studentService.updateStudentProfile(
                currentStudent.getId(), college, department, semester, phone);
        System.out.println("[SUCCESS] Profile updated:");
        updated.displayProfile();
    }

    private void handleProjectAnalytics() {
        System.out.println("\n=== PLATFORM ANALYTICS, 2D MATRIX & SORTED DIRECTORIES ===");
        System.out.println(" 1. Comprehensive Platform Analytics Dashboard (KPIs, Metrics, Leaderboard)");
        System.out.println(" 2. Subject Popularity Breakdown (Frequency Count & Ranking)");
        System.out.println(" 3. Alphabetical Subject Index (TreeMap Sorted Keys)");
        System.out.println(" 4. Semester Distribution Matrix (1D Array Analysis)");
        System.out.println(" 5. Top Active Student Sellers Leaderboard");
        System.out.println(" 6. 2D Semester x Category Matrix (StringUtils)");
        System.out.println(" 7. Sorted Unique Subjects & Authors Directories (TreeSet)");
        System.out.println(" 8. Back");

        int choice = readIntChoice("Choose report view (1-8): ", 1, 8);
        switch (choice) {
            case 1:
                System.out.println(projectReportService.generateComprehensiveReport());
                break;
            case 2: {
                System.out.println("\n--- SUBJECT POPULARITY RANKING (HashMap + Stream grouping) ---");
                System.out.printf("  %-4s | %-36s | %-12s%n", "Rank", "Subject Name", "Total Books");
                System.out.println("  -----+--------------------------------------+-------------");
                Map<String, Long> popular = projectReportService.getSubjectPopularityMap();
                int r = 1;
                for (Map.Entry<String, Long> e : popular.entrySet()) {
                    System.out.printf("  #%-3d | %-36s | %-12d%n", r++, e.getKey(), e.getValue());
                }
                break;
            }
            case 3: {
                System.out.println("\n--- SUBJECTS SORTED ALPHABETICALLY (TreeMap Sorted Keys) ---");
                TreeMap<String, Long> sortedSubjects = projectReportService.getSubjectsSortedAlphabetically();
                for (Map.Entry<String, Long> e : sortedSubjects.entrySet()) {
                    System.out.printf("  - %-36s : %2d book(s)%n", e.getKey(), e.getValue());
                }
                break;
            }
            case 4: {
                System.out.println("\n--- TEXTBOOK DISTRIBUTION ACROSS SEMESTERS (1D Array) ---");
                int[] dist = projectReportService.getSemesterDistribution();
                for (int sem = 1; sem <= 8; sem++) {
                    System.out.printf("  Semester %d: %2d books%n", sem, dist[sem]);
                }
                break;
            }
            case 5: {
                System.out.println("\n--- TOP ACTIVE STUDENT SELLERS LEADERBOARD ---");
                System.out.printf("  %-4s | %-18s | %-22s | %-6s | %-7s | %-6s | %-6s | %-8s%n",
                        "Rank", "Student Name", "College", "Rating", "Listed", "Sold", "Swapped", "Score");
                System.out.println("  -----+--------------------+------------------------+--------+---------+--------+--------+---------");
                List<ProjectReportService.SellerActivity> top = projectReportService.getMostActiveSellers(10);
                int rank = 1;
                for (ProjectReportService.SellerActivity sa : top) {
                    System.out.printf("  #%-3d | %-18s | %-22s | %4.1f★  | %-7d | %-6d | %-6d | %-8d%n",
                            rank++,
                            sa.getStudent().getName(),
                            truncate(sa.getStudent().getCollege(), 22),
                            sa.getRating(),
                            sa.getBooksListed(),
                            sa.getBooksSold(),
                            sa.getBooksExchanged(),
                            sa.getTotalActivityScore());
                }
                break;
            }
            case 6: {
                System.out.println("\n--- 2D SEMESTER x CATEGORY MATRIX ---");
                String[][] matrix = StringUtils.buildSemesterSubjectMatrix(bookService.getAllBooks());
                StringUtils.printMatrix(matrix);
                break;
            }
            case 7: {
                System.out.println("\n--- UNIQUE SUBJECTS (TreeSet A-Z) ---");
                for (String s : dataStore.getUniqueSubjects()) {
                    System.out.println("  • " + s);
                }
                System.out.println("\n--- UNIQUE AUTHORS (TreeSet A-Z) ---");
                for (String a : dataStore.getUniqueAuthors()) {
                    System.out.println("  • " + a);
                }
                break;
            }
            default:
                break;
        }
    }

    private void handleCsvExports() {
        System.out.println("\n=== EXPORT SYSTEM REPORTS TO CSV & TEXT ===");
        System.out.println("NOTE: CSV files are written to 'exports/' and text report to 'data/bookloop_report.txt'.");
        System.out.println("--------------------------------------------------------------------------------");
        System.out.println(" 1. Export All 5 Datasets to CSV (Students, Books, Requests, Ratings, Analytics)");
        System.out.println(" 2. Export Student Directory (exports/students_export.csv)");
        System.out.println(" 3. Export Book Listings Catalog (exports/books_export.csv)");
        System.out.println(" 4. Export Exchange Transaction History (exports/requests_export.csv)");
        System.out.println(" 5. Export Seller Ratings & Reviews (exports/ratings_export.csv)");
        System.out.println(" 6. Export Formatted Text Report (data/bookloop_report.txt)");
        System.out.println(" 7. Back");

        int choice = readIntChoice("Choose export option (1-7): ", 1, 7);
        try {
            switch (choice) {
                case 1: {
                    System.out.println("\nExporting all datasets to exports/ directory...");
                    List<CsvExportService.ExportResult> results = csvExportService.exportAll(dataStore, projectReportService);
                    System.out.println("\n--- BATCH EXPORT SUMMARY ---");
                    for (CsvExportService.ExportResult res : results) {
                        System.out.println("  " + res);
                    }
                    System.out.println("\n[SUCCESS] All datasets successfully exported to exports/ directory.");
                    break;
                }
                case 2: {
                    String path = CsvExportService.DEFAULT_EXPORT_DIR + File.separator + "students_export.csv";
                    CsvExportService.ExportResult res = csvExportService.exportStudents(studentService.getAllStudents(), path);
                    System.out.println("\n[SUCCESS] " + res);
                    break;
                }
                case 3: {
                    String path = CsvExportService.DEFAULT_EXPORT_DIR + File.separator + "books_export.csv";
                    CsvExportService.ExportResult res = csvExportService.exportBooks(bookService.getAllBooks(), path);
                    System.out.println("\n[SUCCESS] " + res);
                    break;
                }
                case 4: {
                    String path = CsvExportService.DEFAULT_EXPORT_DIR + File.separator + "requests_export.csv";
                    CsvExportService.ExportResult res = csvExportService.exportRequests(exchangeService.getAllRequests(), path);
                    System.out.println("\n[SUCCESS] " + res);
                    break;
                }
                case 5: {
                    String path = CsvExportService.DEFAULT_EXPORT_DIR + File.separator + "ratings_export.csv";
                    CsvExportService.ExportResult res = csvExportService.exportRatings(new ArrayList<>(ratingService.getAllReviews()), path);
                    System.out.println("\n[SUCCESS] " + res);
                    break;
                }
                case 6: {
                    FileStorageManager.exportDataReport(
                            studentService.getAllStudents(),
                            bookService.getAllBooks(),
                            exchangeService.getAllRequests(),
                            new ArrayList<>(ratingService.getAllReviews())
                    );
                    break;
                }
                default:
                    break;
            }
        } catch (IOException e) {
            System.out.println("[ERROR] Failed to export file: " + e.getMessage());
        }
    }

    private void handleCsvImport() {
        System.out.println("\n=== BULK IMPORT BOOKS FROM CSV ===");
        System.out.println("Expected columns: title,author,isbn,subject,category,semester,edition,condition,price,listingType,preferredExchange,description,sellerId");
        System.out.print("Enter path to CSV file (e.g. data/import_books.csv): ");
        String path = scanner.nextLine().trim();
        if (path.isEmpty()) {
            System.out.println("[CANCELLED] No file path entered.");
            return;
        }
        try {
            CsvImportService.ImportResult res = csvImportService.importBooksFromCsv(path, dataStore, currentStudent);
            System.out.println("\n" + res);
            if (!res.getErrorMessages().isEmpty()) {
                System.out.println("Row Validation Errors:");
                for (String err : res.getErrorMessages()) {
                    System.out.println("  - " + err);
                }
            }
        } catch (IOException e) {
            System.out.println("[ERROR] Could not read import CSV: " + e.getMessage());
        }
    }

    private void handleThreadMonitorAndLogs() {
        System.out.println("\n=== THREAD MONITOR, ALERTS & ACTIVITY LOG ===");
        System.out.println(ThreadMonitor.formatThreadMonitorReport(
                autoSaveManager,
                notificationWorker.getThread()
        ));

        System.out.printf("NotificationWorker Processed Events: %d | Audit Log: %s%n",
                notificationWorker.getProcessedCount(), notificationWorker.getAuditLogPath());

        List<String> recentAlerts = notificationWorker.getRecentAlerts();
        System.out.println("\n--- RECENT NOTIFICATION ALERTS ---");
        if (recentAlerts.isEmpty()) {
            System.out.println("  (No asynchronous alerts queued yet.)");
        } else {
            for (int i = 0; i < Math.min(8, recentAlerts.size()); i++) {
                System.out.println("  " + recentAlerts.get(i));
            }
        }

        System.out.println("\n--- RECENT ACTIVITY LOG ---");
        List<String> logs = dataStore.getActivityLog();
        for (int i = 0; i < Math.min(10, logs.size()); i++) {
            System.out.println("  " + logs.get(i));
        }

        System.out.println("\n--- SEARCH HISTORY (StringBuffer & LinkedHashSet) ---");
        List<String> searches = dataStore.getRecentSearches();
        System.out.println("  Recent Searches: " + (searches.isEmpty() ? "(none)" : String.join(", ", searches)));
        String bufferLog = StringUtils.sharedSearchHistoryBuffer.toString().trim();
        if (!bufferLog.isEmpty()) {
            System.out.println("  StringBuffer entries recorded: " + bufferLog.split("\n").length);
        }
    }

    private void handleSystemTools() {
        System.out.println("\n=== SYSTEM TOOLS (STREAMTOKENIZER, MYSQL & BASELINE RESET) ===");
        System.out.println(" 1. Run StreamTokenizer Demo (data/students.csv)");
        System.out.println(" 2. Check / Re-probe MySQL Connection Status");
        System.out.println(" 3. Reload Live Data from MySQL Database");
        System.out.println(" 4. Reset DataStore to Baseline Dummy Dataset");
        System.out.println(" 5. Back");

        int choice = readIntChoice("Option (1-5): ", 1, 5);
        switch (choice) {
            case 1:
                try {
                    FileStorageManager.demonstrateStreamTokenizer();
                } catch (IOException e) {
                    System.out.println("[ERROR] StreamTokenizer failed: " + e.getMessage());
                }
                break;
            case 2: {
                boolean reachable = DBConnection.refreshAvailability();
                dataStore.setDatabaseConnected(reachable);
                System.out.println("MySQL URL:       " + DBConnection.getDbUrl());
                System.out.println("MySQL Reachable: " + reachable);
                if (!reachable && !DBConnection.getLastError().isEmpty()) {
                    System.out.println("Last Status:     " + DBConnection.getLastError());
                }
                break;
            }
            case 3:
                if (DBConnection.refreshAvailability()) {
                    try {
                        DBConnection.initializeSchema();
                        dataStore.setDatabaseConnected(true);
                        dataStore.loadFromDatabase();
                        this.currentStudent = studentService.getStudentById("STU101");
                        System.out.println("[SUCCESS] Reloaded live records from MySQL database.");
                    } catch (SQLException e) {
                        System.out.println("[ERROR] Failed to reload from MySQL: " + e.getMessage());
                    }
                } else {
                    System.out.println("[INFO] MySQL is offline (" + DBConnection.getLastError() + ").");
                }
                break;
            case 4:
                System.out.print("Are you sure you want to reset all data back to original dummy records? (y/n): ");
                String c = scanner.nextLine().trim();
                if (c.equalsIgnoreCase("y") || c.equalsIgnoreCase("yes")) {
                    DummyData.resetToDefault(dataStore);
                    this.currentStudent = studentService.getStudentById("STU101");
                    System.out.println("[SUCCESS] System reset back to baseline dummy dataset successfully!");
                }
                break;
            default:
                break;
        }
    }

    private void handleSaveAndExit() {
        System.out.println("\n--- Saving All Data & Shutting Down Daemons ---");
        try {
            dataStore.saveToFiles();
            System.out.println("[SUCCESS] Saved CSV datasets and binary metadata (data/metadata.dat).");
            System.out.printf("  Students: %d | Books: %d | Requests: %d | Ratings: %d | Storage: %s%n",
                    studentService.getAllStudents().size(),
                    bookService.getAllBooks().size(),
                    exchangeService.getAllRequests().size(),
                    ratingService.getAllReviews().size(),
                    dataStore.isDatabaseConnected() ? "MySQL (Synced)" : "CSV Fallback");
        } catch (IOException e) {
            System.out.println("[ERROR] Failed to save CSV/metadata files: " + e.getMessage());
        }

        if (autoSaveManager != null) {
            autoSaveManager.shutdown();
            try {
                autoSaveManager.join(1500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (notificationWorker != null) {
            notificationWorker.shutdown();
            try {
                notificationWorker.join(1500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        System.out.println("\nThank you for using BookLoop! Happy studying and exchanging.");
    }

    private void displayBookListBrief(String title, List<Book> books) {
        System.out.println("\n--- " + title + " (" + books.size() + " books) ---");
        if (books.isEmpty()) {
            System.out.println("No matching books found.");
            return;
        }
        System.out.printf("%-7s | %-32s | %-20s | %-6s | %-7s | %-12s%n",
                "ID", "Title", "Author", "Sem", "Price", "Type");
        System.out.println("-----------------------------------------------------------------------------------------");
        for (Book b : books) {
            System.out.printf("%-7s | %-32s | %-20s | Sem %-2d | Rs.%-5.0f | %-12s%n",
                    b.getId(),
                    truncate(b.getTitle(), 32),
                    truncate(b.getAuthor(), 20),
                    b.getSemester(),
                    b.getPrice(),
                    b.getListingType().getDisplayName());
        }
    }

    private int readIntChoice(String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            try {
                int val = Integer.parseInt(input);
                if (val >= min && val <= max) {
                    return val;
                }
                System.out.printf("Please enter a number between %d and %d.%n", min, max);
            } catch (NumberFormatException e) {
                System.out.println("Invalid numeric input. Please enter a valid number.");
            }
        }
    }

    private double readDouble(String prompt, double min, double max) {
        while (true) {
            System.out.print(prompt);
            String input = scanner.nextLine().trim();
            try {
                double val = Double.parseDouble(input);
                if (val >= min && val <= max) {
                    return val;
                }
                System.out.printf("Please enter a value between %.1f and %.1f.%n", min, max);
            } catch (NumberFormatException e) {
                System.out.println("Invalid number format. Please enter a valid decimal number.");
            }
        }
    }

    private String truncate(String text, int maxLen) {
        if (text == null) return "";
        if (text.length() <= maxLen) return text;
        return text.substring(0, maxLen - 3) + "...";
    }
}
