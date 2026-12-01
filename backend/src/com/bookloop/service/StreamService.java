package com.bookloop.service;

import com.bookloop.data.DataStore;
import com.bookloop.model.*;
import com.bookloop.util.GenericPair;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

// stream queries, filters, pagination wagera isme h
public class StreamService {

    private final DataStore store;

    public StreamService(DataStore store) {
        this.store = store;
    }

    // testing predicate, function, consumer, supplier with lambdas
    public void demonstrateFunctionalInterfaces() {
        System.out.println("\n--- FUNCTIONAL INTERFACES & LAMBDA EXPRESSIONS ---");

        // check price > 500
        Predicate<Book> isExpensive = book -> book.getPrice() > 500.0;
        // check cs category
        Predicate<Book> isCSBook = (Book book) -> {
            String category = book.getCategory();
            return category != null && category.equalsIgnoreCase("Computer Science");
        };

        // formats book info string
        Function<Book, String> bookSummary = book ->
                String.format("[%s] \"%s\" - Rs.%.0f", book.getId(), book.getTitle(), book.getPrice());

        // prints one book
        Consumer<Book> printBook = book ->
                System.out.printf("  > %s by %s (Rs.%.0f)%n", book.getTitle(), book.getAuthor(), book.getPrice());

        // current time string
        Supplier<String> timestampSupplier = () ->
                java.time.LocalDateTime.now().toString();

        List<Book> books = store.getActiveBooks();
        System.out.println("\nExpensive CS Books (using Predicate):");
        books.stream()
             .filter(isExpensive.and(isCSBook))
             .forEach(printBook);

        System.out.println("\nBook summaries (using Function):");
        books.stream()
             .limit(5)
             .map(bookSummary)
             .forEach(System.out::println);

        System.out.println("\nTimestamp: " + timestampSupplier.get());
    }

    // filter active books by subject
    public List<Book> filterBooksBySubject(String subject) {
        return store.getActiveBooks().stream()
                .filter(book -> book.getSubject().equalsIgnoreCase(subject))
                .collect(Collectors.toList());
    }

    // books inside min-max price range sorted low to high
    public List<Book> findBooksInPriceRange(double minPrice, double maxPrice) {
        return store.getActiveBooks().stream()
                .filter(book -> book.getPrice() >= minPrice && book.getPrice() <= maxPrice)
                .sorted(Comparator.comparingDouble(Book::getPrice))
                .collect(Collectors.toList());
    }

    // low to high price sort
    public List<Book> sortBooksByPrice() {
        return store.getActiveBooks().stream()
                .sorted(Comparator.comparingDouble(Book::getPrice))
                .collect(Collectors.toList());
    }

    // high to low price sort
    public List<Book> sortBooksByPriceDescending() {
        return store.getActiveBooks().stream()
                .sorted(Comparator.comparingDouble(Book::getPrice).reversed())
                .collect(Collectors.toList());
    }

    // group books sem wise
    public Map<Integer, List<Book>> groupBooksBySemester() {
        return store.getActiveBooks().stream()
                .collect(Collectors.groupingBy(Book::getSemester));
    }

    // unique subject names sorted A-Z
    public List<String> getDistinctSubjects() {
        return store.getActiveBooks().stream()
                .map(Book::getSubject)
                .distinct()
                .sorted()
                .collect(Collectors.toList());
    }

    // top n mehengi books
    public List<Book> getTopExpensiveBooks(int n) {
        return store.getActiveBooks().stream()
                .sorted(Comparator.comparingDouble(Book::getPrice).reversed())
                .limit(n)
                .collect(Collectors.toList());
    }

    // pagination using skip & limit
    public List<Book> getBooksPaginated(int page, int pageSize) {
        return store.getActiveBooks().stream()
                .sorted(Comparator.comparing(Book::getTitle, String.CASE_INSENSITIVE_ORDER))
                .skip((long) (page - 1) * pageSize)
                .limit(pageSize)
                .collect(Collectors.toList());
    }

    // sellers with rating >= minRating
    public List<GenericPair<String, Double>> getHighlyRatedSellers(double minRating) {
        return store.getAllStudents().stream()
                .filter(s -> s.getRating() >= minRating)
                .sorted(Comparator.comparingDouble(Student::getRating).reversed())
                .map(s -> new GenericPair<>(
                        s.getName() + " (" + s.getCollege() + ")",
                        s.getRating()
                ))
                .collect(Collectors.toList());
    }

    // total price of all active books
    public double getTotalCatalogValue() {
        return store.getActiveBooks().stream()
                .mapToDouble(Book::getPrice)
                .sum();
    }

    // avg book price
    public OptionalDouble getAverageBookPrice() {
        return store.getActiveBooks().stream()
                .mapToDouble(Book::getPrice)
                .average();
    }

    // har category me kitni books h
    public Map<String, Long> countBooksByCategory() {
        return store.getActiveBooks().stream()
                .collect(Collectors.groupingBy(Book::getCategory, Collectors.counting()));
    }

    // comma seperated book titles string
    public String getBookTitlesList(int limit) {
        return store.getActiveBooks().stream()
                .map(Book::getTitle)
                .limit(limit)
                .collect(Collectors.joining(", "));
    }

    // sbse sasti book
    public Optional<Book> findCheapestBook() {
        return store.getActiveBooks().stream()
                .min(Comparator.comparingDouble(Book::getPrice));
    }

    // sbse mehengi book
    public Optional<Book> findMostExpensiveBook() {
        return store.getActiveBooks().stream()
                .max(Comparator.comparingDouble(Book::getPrice));
    }

    // filter by sale / exchange / both
    public List<Book> getBooksByListingType(ListingType type) {
        return store.getActiveBooks().stream()
                .filter(b -> b.getListingType() == type)
                .collect(Collectors.toList());
    }

    // requests filtered by status, latest date pehle
    public List<ExchangeRequest> getRequestsByStatus(RequestStatus status) {
        return store.getAllRequests().stream()
                .filter(r -> r.getStatus() == status)
                .sorted(Comparator.comparing(ExchangeRequest::getRequestDate).reversed())
                .collect(Collectors.toList());
    }

    // prints some sample stream outputs on console
    public void demonstrateFullStreamPipeline() {
        System.out.println("\n--- FULL STREAM API PIPELINE DEMONSTRATION ---");

        List<Book> books = store.getActiveBooks();

        // unique cs subjects (max 5)
        System.out.println("\n[Pipeline 1] Distinct subjects from CS books (limit 5):");
        List<String> csSubjects = books.stream()
                .filter(b -> "Computer Science".equalsIgnoreCase(b.getCategory()))
                .map(Book::getSubject)
                .distinct()
                .sorted()
                .limit(5)
                .collect(Collectors.toList());
        csSubjects.forEach(s -> System.out.println("  - " + s));

        // page 2 books
        System.out.println("\n[Pipeline 2] Books page 2 (skip 5, take 5):");
        books.stream()
                .sorted(Comparator.comparing(Book::getTitle, String.CASE_INSENSITIVE_ORDER))
                .skip(5)
                .limit(5)
                .forEach(b -> System.out.printf("  [%s] \"%s\" - Rs.%.0f%n",
                        b.getId(), b.getTitle(), b.getPrice()));

        // under 400rs books
        System.out.println("\n[Pipeline 3] Affordable books (<= Rs.400) titles:");
        String affordableTitles = books.stream()
                .filter(b -> b.getPrice() <= 400.0)
                .sorted(Comparator.comparingDouble(Book::getPrice))
                .map(b -> b.getTitle() + " (Rs." + (int) b.getPrice() + ")")
                .collect(Collectors.joining(" | "));
        System.out.println("  " + affordableTitles);

        // sem wise count
        System.out.println("\n[Pipeline 4] Book count by semester:");
        Map<Integer, Long> semesterCounts = books.stream()
                .collect(Collectors.groupingBy(Book::getSemester, Collectors.counting()));
        semesterCounts.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(e -> System.out.printf("  Semester %d: %d books%n", e.getKey(), e.getValue()));

        // price stats summary
        System.out.println("\n[Pipeline 5] Price statistics:");
        DoubleSummaryStatistics priceStats = books.stream()
                .mapToDouble(Book::getPrice)
                .summaryStatistics();
        System.out.printf("  Total: Rs.%.0f | Avg: Rs.%.0f | Min: Rs.%.0f | Max: Rs.%.0f | Count: %d%n",
                priceStats.getSum(), priceStats.getAverage(),
                priceStats.getMin(), priceStats.getMax(), priceStats.getCount());

        // top 5 sellers
        System.out.println("\n[Pipeline 6] Top 5 highly rated sellers:");
        store.getAllStudents().stream()
                .filter(s -> s.getReviewCount() > 0)
                .sorted(Comparator.comparingDouble(Student::getRating).reversed())
                .limit(5)
                .forEach(s -> System.out.printf("  %s (%.1f★, %d reviews) - %s%n",
                        s.getName(), s.getRating(), s.getReviewCount(), s.getCollege()));
    }
}
