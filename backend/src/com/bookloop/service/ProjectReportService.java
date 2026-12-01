package com.bookloop.service;

import com.bookloop.data.DataStore;
import com.bookloop.model.*;

import java.util.*;
import java.util.stream.Collectors;

// stats, counts aur executive report banata h
public class ProjectReportService {

    private final DataStore store;

    public ProjectReportService(DataStore store) {
        this.store = store;
    }

    public int getTotalRegisteredStudents() {
        return store.getAllStudents().size();
    }

    public int getTotalListedBooks() {
        return store.getAllBooks().size();
    }

    public long getAvailableBooksCount() {
        return store.getActiveBooks().size();
    }

    public long getBooksAvailableForSaleCount() {
        return store.getActiveBooks().stream()
                .filter(b -> b.getListingType() == ListingType.FOR_SALE || b.getListingType() == ListingType.BOTH)
                .count();
    }

    public long getBooksAvailableForExchangeCount() {
        return store.getActiveBooks().stream()
                .filter(b -> b.getListingType() == ListingType.FOR_EXCHANGE || b.getListingType() == ListingType.BOTH)
                .count();
    }

    public long getBooksAvailableBothCount() {
        return store.getActiveBooks().stream()
                .filter(b -> b.getListingType() == ListingType.BOTH)
                .count();
    }

    private long countRequestsByStatus(RequestStatus status) {
        return store.getAllRequests().stream()
                .filter(r -> r.getStatus() == status)
                .count();
    }

    public long getTotalPendingRequests() {
        return countRequestsByStatus(RequestStatus.PENDING);
    }

    public long getTotalAcceptedRequests() {
        return countRequestsByStatus(RequestStatus.ACCEPTED);
    }

    public long getTotalRejectedRequests() {
        return countRequestsByStatus(RequestStatus.REJECTED);
    }

    public long getTotalCompletedRequests() {
        return countRequestsByStatus(RequestStatus.COMPLETED);
    }

    public double getAverageSellerRating() {
        return store.getAllStudents().stream()
                .mapToDouble(Student::getRating)
                .average()
                .orElse(0.0);
    }

    public double getTotalCatalogValuation() {
        return store.getAllBooks().stream()
                .mapToDouble(Book::getPrice)
                .sum();
    }

    // subject wise book count nikal ke popularity order me sort krta h
    public Map<String, Long> getSubjectPopularityMap() {
        // pehle freq count map bana lo
        Map<String, Long> frequencyMap = store.getAllBooks().stream()
                .collect(Collectors.groupingBy(Book::getSubject, HashMap::new, Collectors.counting()));

        // count desc, tie pe name A-Z
        return frequencyMap.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (e1, e2) -> e1,
                        LinkedHashMap::new
                ));
    }

    // alphabetical order me subject counts using TreeMap
    public TreeMap<String, Long> getSubjectsSortedAlphabetically() {
        TreeMap<String, Long> treeMap = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Book b : store.getAllBooks()) {
            treeMap.put(b.getSubject(), treeMap.getOrDefault(b.getSubject(), 0L) + 1L);
        }
        return treeMap;
    }

    // har sem me kitni books h (index 1..8 use hota h, 0 khali chhoda h)
    public int[] getSemesterDistribution() {
        int[] semesterCounts = new int[9]; // 0 unused

        for (Book book : store.getAllBooks()) {
            int sem = book.getSemester();
            if (sem >= 1 && sem <= 8) {
                semesterCounts[sem]++;
            }
        }
        return semesterCounts;
    }

    // holder class for seller leaderboard stats
    public static class SellerActivity {
        private final Student student;
        private final int booksListed;
        private final int booksSold;
        private final int booksExchanged;
        private final double rating;
        private final int totalActivityScore;

        public SellerActivity(Student student, int booksListed, int booksSold,
                              int booksExchanged, double rating) {
            this.student = student;
            this.booksListed = booksListed;
            this.booksSold = booksSold;
            this.booksExchanged = booksExchanged;
            this.rating = rating;
            // apna custom score formula
            this.totalActivityScore = (int) (booksListed * 2 + booksSold * 5 + booksExchanged * 4 + (rating * 3));
        }

        public Student getStudent() { return student; }
        public int getBooksListed() { return booksListed; }
        public int getBooksSold() { return booksSold; }
        public int getBooksExchanged() { return booksExchanged; }
        public double getRating() { return rating; }
        public int getTotalActivityScore() { return totalActivityScore; }
    }

    // top active sellers return krta h score ke basis pe
    public List<SellerActivity> getMostActiveSellers(int limit) {
        // kitni books list ki h har seller ne
        Map<String, Integer> sellerBookCounts = new HashMap<>();
        for (Book b : store.getAllBooks()) {
            sellerBookCounts.put(b.getSellerId(), sellerBookCounts.getOrDefault(b.getSellerId(), 0) + 1);
        }

        List<SellerActivity> activities = new ArrayList<>();
        for (Student s : store.getAllStudents()) {
            int listed = sellerBookCounts.getOrDefault(s.getId(), 0);
            activities.add(new SellerActivity(
                    s, listed, s.getBooksSold(), s.getBooksExchanged(), s.getRating()
            ));
        }

        // highest score first
        return activities.stream()
                .sorted(Comparator.comparingInt(SellerActivity::getTotalActivityScore)
                        .thenComparingDouble(SellerActivity::getRating)
                        .reversed())
                .limit(limit > 0 ? limit : 5)
                .collect(Collectors.toList());
    }

    // har college se kitne students h
    public Map<String, Integer> getCollegeParticipationMap() {
        Map<String, Integer> collegeMap = new HashMap<>();
        for (Student s : store.getAllStudents()) {
            collegeMap.put(s.getCollege(), collegeMap.getOrDefault(s.getCollege(), 0) + 1);
        }
        return collegeMap;
    }

    // poora terminal report string banata h
    public String generateComprehensiveReport() {
        StringBuilder sb = new StringBuilder();

        sb.append("================================================================================\n");
        sb.append("                BOOKLOOP PLATFORM ANALYTICS & EXECUTIVE REPORT                  \n");
        sb.append("                Generated: ").append(java.time.LocalDateTime.now()).append("\n");
        sb.append("================================================================================\n\n");

        // basic overview counts
        sb.append("1. CORE PLATFORM METRICS\n");
        sb.append("--------------------------------------------------------------------------------\n");
        sb.append(String.format("  %-38s : %d students%n", "Total Registered Students", getTotalRegisteredStudents()));
        sb.append(String.format("  %-38s : %d books%n", "Total Textbooks Listed (All-Time)", getTotalListedBooks()));
        sb.append(String.format("  %-38s : %d books%n", "Active Books Currently in Catalog", getAvailableBooksCount()));
        sb.append(String.format("  %-38s : %d books%n", "Books Available for Sale", getBooksAvailableForSaleCount()));
        sb.append(String.format("  %-38s : %d books%n", "Books Available for Exchange/Swap", getBooksAvailableForExchangeCount()));
        sb.append(String.format("  %-38s : %d books%n", "Dual-Option Books (Sale & Swap)", getBooksAvailableBothCount()));
        sb.append(String.format("  %-38s : Rs. %,.2f%n", "Total Catalog Valuation", getTotalCatalogValuation()));
        sb.append(String.format("  %-38s : %.2f / 5.00 ★%n", "Platform Average Seller Rating", getAverageSellerRating()));

        // requests stats
        sb.append("\n2. TRANSACTION & EXCHANGE REQUEST LIFECYCLE\n");
        sb.append("--------------------------------------------------------------------------------\n");
        sb.append(String.format("  %-38s : %d requests%n", "Pending Requests (Awaiting Seller)", getTotalPendingRequests()));
        sb.append(String.format("  %-38s : %d requests%n", "Accepted Requests (In Progress)", getTotalAcceptedRequests()));
        sb.append(String.format("  %-38s : %d requests%n", "Completed Transactions", getTotalCompletedRequests()));
        sb.append(String.format("  %-38s : %d requests%n", "Rejected Requests", getTotalRejectedRequests()));

        // sem wise bar chart
        sb.append("\n3. TEXTBOOK DISTRIBUTION ACROSS SEMESTERS (1D ARRAY)\n");
        sb.append("--------------------------------------------------------------------------------\n");
        int[] semDist = getSemesterDistribution();
        for (int sem = 1; sem <= 8; sem++) {
            int count = semDist[sem];
            int barLen = count * 2;
            StringBuilder bar = new StringBuilder();
            for (int b = 0; b < barLen; b++) bar.append("■");
            sb.append(String.format("  Semester %d : %2d books | %s%n", sem, count, bar));
        }

        // top 10 popular subjects
        sb.append("\n4. TOP MOST POPULAR ACADEMIC SUBJECTS (FREQUENCY RANKING)\n");
        sb.append("--------------------------------------------------------------------------------\n");
        sb.append(String.format("  %-4s | %-36s | %-12s%n", "Rank", "Subject Name", "Total Books"));
        sb.append("  -----+--------------------------------------+-------------\n");
        Map<String, Long> popularSubjects = getSubjectPopularityMap();
        int rank = 1;
        for (Map.Entry<String, Long> entry : popularSubjects.entrySet()) {
            sb.append(String.format("  #%-3d | %-36s | %-12d%n", rank++, entry.getKey(), entry.getValue()));
            if (rank > 10) break; // bas top 10 dikhana h
        }

        // top 5 sellers table
        sb.append("\n5. MOST ACTIVE STUDENT SELLERS LEADERBOARD\n");
        sb.append("--------------------------------------------------------------------------------\n");
        sb.append(String.format("  %-4s | %-18s | %-20s | %-6s | %-7s | %-6s | %-6s%n",
                "Rank", "Student Name", "College", "Rating", "Listed", "Sold", "Swapped"));
        sb.append("  -----+--------------------+----------------------+--------+---------+--------+--------\n");
        List<SellerActivity> topSellers = getMostActiveSellers(5);
        int sellerRank = 1;
        for (SellerActivity sa : topSellers) {
            sb.append(String.format("  #%-3d | %-18s | %-20s | %4.1f★  | %-7d | %-6d | %-6d%n",
                    sellerRank++,
                    sa.getStudent().getName(),
                    truncate(sa.getStudent().getCollege(), 20),
                    sa.getRating(),
                    sa.getBooksListed(),
                    sa.getBooksSold(),
                    sa.getBooksExchanged()));
        }

        // college wise student count
        sb.append("\n6. CAMPUS & UNIVERSITY PARTICIPATION (STUDENT NETWORK)\n");
        sb.append("--------------------------------------------------------------------------------\n");
        Map<String, Integer> colleges = getCollegeParticipationMap();
        for (Map.Entry<String, Integer> entry : colleges.entrySet()) {
            sb.append(String.format("  - %-42s : %2d student(s)%n", entry.getKey(), entry.getValue()));
        }

        sb.append("================================================================================\n");
        return sb.toString();
    }

    private String truncate(String str, int max) {
        if (str == null) return "";
        return str.length() <= max ? str : str.substring(0, max - 3) + "...";
    }
}
