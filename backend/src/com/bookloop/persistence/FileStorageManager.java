package com.bookloop.persistence;

import com.bookloop.exception.DataPersistenceException;
import com.bookloop.model.*;
import com.bookloop.util.StringUtils;

import java.io.*;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

public class FileStorageManager {

    private static final String DATA_DIR = "data";
    private static final String STUDENTS_FILE = DATA_DIR + File.separator + "students.csv";
    private static final String BOOKS_FILE = DATA_DIR + File.separator + "books.csv";
    private static final String REQUESTS_FILE = DATA_DIR + File.separator + "requests.csv";
    private static final String RATINGS_FILE = DATA_DIR + File.separator + "ratings.csv";
    private static final String WISHLIST_FILE = DATA_DIR + File.separator + "wishlist.csv";
    private static final String MESSAGES_FILE = DATA_DIR + File.separator + "messages.csv";
    private static final String METADATA_FILE = DATA_DIR + File.separator + "metadata.dat";

    // data folder nhi ho toh create krdo
    private static void ensureDataDirectory() {
        File dir = new File(DATA_DIR);
        if (!dir.exists()) {
            boolean created = dir.mkdirs();
            if (!created) {
                throw new DataPersistenceException("Failed to create data directory: " + DATA_DIR);
            }
        }
    }

    // check krta h saved csv files already hai ya dummy data load krna padega
    public static boolean savedDataExists() {
        File studentsFile = new File(STUDENTS_FILE);
        File booksFile = new File(BOOKS_FILE);
        return studentsFile.exists() && studentsFile.length() > 0 &&
               booksFile.exists() && booksFile.length() > 0;
    }

    public static void saveStudents(List<Student> students) throws IOException {
        ensureDataDirectory();
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(STUDENTS_FILE))) {
            writer.write("id,name,email,phone,joinedDate,college,department,semester,rating,reviewCount,booksSold,booksExchanged");
            writer.newLine();

            for (Student s : students) {
                writer.write(StringUtils.buildCSVLine(
                        s.getId(),
                        s.getName(),
                        s.getEmail(),
                        s.getPhone(),
                        s.getJoinedDate(),
                        s.getCollege(),
                        s.getDepartment(),
                        String.valueOf(s.getSemester()),
                        String.valueOf(s.getRating()),
                        String.valueOf(s.getReviewCount()),
                        String.valueOf(s.getBooksSold()),
                        String.valueOf(s.getBooksExchanged())
                ));
                writer.newLine();
            }
            writer.flush();
        }
    }

    public static void saveBooks(List<Book> books) throws IOException {
        ensureDataDirectory();
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(BOOKS_FILE))) {
            writer.write("id,title,author,isbn,subject,category,semester,edition,condition,price,listingType,preferredExchange,description,sellerId,sellerName,sellerCollege,sellerRating,status,dateListed");
            writer.newLine();

            for (Book b : books) {
                writer.write(StringUtils.buildCSVLine(
                        b.getId(),
                        b.getTitle(),
                        b.getAuthor(),
                        b.getIsbn(),
                        b.getSubject(),
                        b.getCategory(),
                        String.valueOf(b.getSemester()),
                        b.getEdition(),
                        b.getCondition().name(),
                        String.valueOf(b.getPrice()),
                        b.getListingType().name(),
                        b.getPreferredExchange(),
                        b.getDescription(),
                        b.getSellerId(),
                        b.getSellerName(),
                        b.getSellerCollege(),
                        String.valueOf(b.getSellerRating()),
                        b.getStatus(),
                        b.getDateListed()
                ));
                writer.newLine();
            }
            writer.flush();
        }
    }

    public static void saveRequests(List<ExchangeRequest> requests) throws IOException {
        ensureDataDirectory();
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(REQUESTS_FILE))) {
            writer.write("id,bookId,bookTitle,bookPrice,sellerId,sellerName,requesterId,requesterName,requestType,offeredBookId,offeredBookTitle,requestDate,status,trackingStep,notes");
            writer.newLine();

            for (ExchangeRequest r : requests) {
                writer.write(StringUtils.buildCSVLine(
                        r.getId(),
                        r.getBookId(),
                        r.getBookTitle(),
                        String.valueOf(r.getBookPrice()),
                        r.getSellerId(),
                        r.getSellerName(),
                        r.getRequesterId(),
                        r.getRequesterName(),
                        r.getRequestType(),
                        r.getOfferedBookId() != null ? r.getOfferedBookId() : "",
                        r.getOfferedBookTitle(),
                        r.getRequestDate(),
                        r.getStatus().name(),
                        String.valueOf(r.getTrackingStep()),
                        r.getNotes()
                ));
                writer.newLine();
            }
            writer.flush();
        }
    }

    public static void saveRatings(List<Rating> ratings) throws IOException {
        ensureDataDirectory();
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(RATINGS_FILE))) {
            writer.write("id,sellerId,reviewerId,reviewerName,rating,comment,date");
            writer.newLine();

            for (Rating r : ratings) {
                writer.write(StringUtils.buildCSVLine(
                        r.getId(),
                        r.getSellerId(),
                        r.getReviewerId(),
                        r.getReviewerName(),
                        String.valueOf(r.getRating()),
                        r.getComment(),
                        r.getDate()
                ));
                writer.newLine();
            }
            writer.flush();
        }
    }

    public static void saveWishlists(Map<String, LinkedHashSet<String>> wishlists) throws IOException {
        ensureDataDirectory();
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(WISHLIST_FILE))) {
            writer.write("studentId,bookId");
            writer.newLine();

            for (Map.Entry<String, LinkedHashSet<String>> entry : wishlists.entrySet()) {
                for (String bookId : entry.getValue()) {
                    writer.write(StringUtils.buildCSVLine(entry.getKey(), bookId));
                    writer.newLine();
                }
            }
            writer.flush();
        }
    }

    public static void saveMessages(List<Message> messages) throws IOException {
        ensureDataDirectory();
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(MESSAGES_FILE))) {
            writer.write("id,senderId,receiverId,bookId,text,timestamp,read");
            writer.newLine();

            for (Message m : messages) {
                writer.write(StringUtils.buildCSVLine(
                        m.getId(),
                        m.getSenderId(),
                        m.getReceiverId(),
                        m.getBookId(),
                        m.getText(),
                        m.getTimestamp(),
                        String.valueOf(m.isRead())
                ));
                writer.newLine();
            }
            writer.flush();
        }
    }

    // id counters binary file me save krne k liye
    public static void saveMetadata(int nextStudentId, int nextBookId,
                                     int nextRequestId, int nextRatingId) throws IOException {
        ensureDataDirectory();
        try (FileOutputStream fos = new FileOutputStream(METADATA_FILE);
             DataOutputStream dos = new DataOutputStream(fos)) {
            dos.writeInt(nextStudentId);
            dos.writeInt(nextBookId);
            dos.writeInt(nextRequestId);
            dos.writeInt(nextRatingId);
            dos.flush();
        }
    }

    // students csv read krke list banata h
    public static List<Student> loadStudents() throws IOException {
        List<Student> students = new ArrayList<>();
        File file = new File(STUDENTS_FILE);
        if (!file.exists()) return students;

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String header = reader.readLine(); // header line skip
            if (header == null) return students;

            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                try {
                    String[] fields = StringUtils.parseCSVLine(line);
                    if (fields.length >= 12) {
                        Student s = new Student(
                            fields[0].trim(),
                            fields[1].trim(),
                            fields[2].trim(),
                            fields[3].trim(),
                            fields[4].trim(),
                            fields[5].trim(),
                            fields[6].trim(),
                            Integer.parseInt(fields[7].trim()),
                            Double.parseDouble(fields[8].trim()),
                            Integer.parseInt(fields[9].trim()),
                            Integer.parseInt(fields[10].trim()),
                            Integer.parseInt(fields[11].trim())
                        );
                        students.add(s);
                    }
                } catch (NumberFormatException e) {
                    System.err.println("[WARN] Skipping malformed student record: " + e.getMessage());
                }
            }
        }
        return students;
    }

    // books csv read krke list return krta h
    public static List<Book> loadBooks() throws IOException {
        List<Book> books = new ArrayList<>();
        File file = new File(BOOKS_FILE);
        if (!file.exists()) return books;

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String header = reader.readLine();
            if (header == null) return books;

            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                try {
                    String[] f = StringUtils.parseCSVLine(line);
                    if (f.length >= 19) {
                        Book b = new Book(
                            f[0].trim(),
                            f[1].trim(),
                            f[2].trim(),
                            f[3].trim(),
                            f[4].trim(),
                            f[5].trim(),
                            Integer.parseInt(f[6].trim()),
                            f[7].trim(),
                            Condition.fromString(f[8].trim()),
                            Double.parseDouble(f[9].trim()),
                            ListingType.fromString(f[10].trim()),
                            f[11].trim(),
                            f[12].trim(),
                            f[13].trim(),
                            f[14].trim(),
                            f[15].trim(),
                            Double.parseDouble(f[16].trim()),
                            f[17].trim(),
                            f[18].trim()
                        );
                        books.add(b);
                    }
                } catch (NumberFormatException e) {
                    System.err.println("[WARN] Skipping malformed book record: " + e.getMessage());
                }
            }
        }
        return books;
    }

    // exchange requests csv se load
    public static List<ExchangeRequest> loadRequests() throws IOException {
        List<ExchangeRequest> requests = new ArrayList<>();
        File file = new File(REQUESTS_FILE);
        if (!file.exists()) return requests;

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String header = reader.readLine();
            if (header == null) return requests;

            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                try {
                    String[] f = StringUtils.parseCSVLine(line);
                    if (f.length >= 15) {
                        ExchangeRequest r = new ExchangeRequest(
                            f[0].trim(),
                            f[1].trim(),
                            f[2].trim(),
                            Double.parseDouble(f[3].trim()),
                            f[4].trim(),
                            f[5].trim(),
                            f[6].trim(),
                            f[7].trim(),
                            f[8].trim(),
                            f[9].trim().isEmpty() ? null : f[9].trim(),
                            f[10].trim(),
                            f[11].trim(),
                            RequestStatus.fromString(f[12].trim()),
                            Integer.parseInt(f[13].trim()),
                            f[14].trim()
                        );
                        requests.add(r);
                    }
                } catch (NumberFormatException e) {
                    System.err.println("[WARN] Skipping malformed request record: " + e.getMessage());
                }
            }
        }
        return requests;
    }

    // ratings csv load krta h
    public static List<Rating> loadRatings() throws IOException {
        List<Rating> ratings = new ArrayList<>();
        File file = new File(RATINGS_FILE);
        if (!file.exists()) return ratings;

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String header = reader.readLine();
            if (header == null) return ratings;

            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                try {
                    String[] f = StringUtils.parseCSVLine(line);
                    if (f.length >= 7) {
                        Rating r = new Rating(
                            f[0].trim(),
                            f[1].trim(),
                            f[2].trim(),
                            f[3].trim(),
                            Double.parseDouble(f[4].trim()),
                            f[5].trim(),
                            f[6].trim()
                        );
                        ratings.add(r);
                    }
                } catch (NumberFormatException e) {
                    System.err.println("[WARN] Skipping malformed rating record: " + e.getMessage());
                }
            }
        }
        return ratings;
    }

    // binary metadata counters read krta h (student, book, req, rating ids)
    public static int[] loadMetadata() throws IOException {
        File file = new File(METADATA_FILE);
        if (!file.exists()) return null;

        try (FileInputStream fis = new FileInputStream(file);
             DataInputStream dis = new DataInputStream(fis)) {
            int[] meta = new int[4];
            meta[0] = dis.readInt();
            meta[1] = dis.readInt();
            meta[2] = dis.readInt();
            meta[3] = dis.readInt();
            return meta;
        }
    }

    // students.csv ko StreamTokenizer se tokenize krke dikhata h
    public static void demonstrateStreamTokenizer() throws IOException {
        File file = new File(STUDENTS_FILE);
        if (!file.exists()) {
            System.out.println("[INFO] No students file found for StreamTokenizer demo.");
            return;
        }

        System.out.println("\n--- STREAMTOKENIZER DEMONSTRATION ---");
        try (FileReader fileReader = new FileReader(file)) {
            StreamTokenizer tokenizer = new StreamTokenizer(fileReader);

            // comma ko delimiter rakhna h aur @ . + wagera word ke part rahenge
            tokenizer.eolIsSignificant(true);
            tokenizer.ordinaryChar(',');
            tokenizer.wordChars('@', '@');
            tokenizer.wordChars('.', '.');
            tokenizer.wordChars('+', '+');
            tokenizer.wordChars('-', '-');
            tokenizer.wordChars('_', '_');

            int tokenCount = 0;
            int wordCount = 0;
            int numberCount = 0;

            System.out.println("First 20 tokens from students.csv:");
            while (tokenizer.nextToken() != StreamTokenizer.TT_EOF && tokenCount < 20) {
                tokenCount++;
                switch (tokenizer.ttype) {
                    case StreamTokenizer.TT_WORD:
                        System.out.printf("  Token %2d: WORD   = \"%s\"%n", tokenCount, tokenizer.sval);
                        wordCount++;
                        break;
                    case StreamTokenizer.TT_NUMBER:
                        System.out.printf("  Token %2d: NUMBER = %.1f%n", tokenCount, tokenizer.nval);
                        numberCount++;
                        break;
                    case StreamTokenizer.TT_EOL:
                        System.out.printf("  Token %2d: END OF LINE%n", tokenCount);
                        break;
                    default:
                        System.out.printf("  Token %2d: CHAR   = '%c'%n", tokenCount, (char) tokenizer.ttype);
                        break;
                }
            }
            System.out.printf("Summary: %d words, %d numbers found in first %d tokens.%n",
                    wordCount, numberCount, tokenCount);
        }
    }

    // poora report txt file me write krta h byte stream se
    public static void exportDataReport(List<Student> students, List<Book> books,
                                         List<ExchangeRequest> requests, List<Rating> ratings)
                                         throws IOException {
        ensureDataDirectory();
        String reportFile = DATA_DIR + File.separator + "bookloop_report.txt";

        try (FileOutputStream fos = new FileOutputStream(reportFile)) {
            StringBuilder report = new StringBuilder();
            report.append("====================================================\n");
            report.append("   BOOKLOOP DATA EXPORT REPORT\n");
            report.append("   Generated: ").append(java.time.LocalDateTime.now()).append("\n");
            report.append("====================================================\n\n");

            report.append("STUDENTS (").append(students.size()).append(" records)\n");
            report.append("----------------------------------------------------\n");
            for (Student s : students) {
                report.append(String.format("  [%s] %s | %s | Sem %d | Rating: %.1f★%n",
                        s.getId(), s.getName(), s.getCollege(), s.getSemester(), s.getRating()));
            }

            report.append("\nBOOKS (").append(books.size()).append(" records)\n");
            report.append("----------------------------------------------------\n");
            for (Book b : books) {
                report.append(String.format("  [%s] \"%s\" by %s | Rs.%.0f | %s%n",
                        b.getId(), b.getTitle(), b.getAuthor(), b.getPrice(), b.getStatus()));
            }

            report.append("\nEXCHANGE REQUESTS (").append(requests.size()).append(" records)\n");
            report.append("----------------------------------------------------\n");
            for (ExchangeRequest r : requests) {
                report.append(String.format("  [%s] %s for \"%s\" | %s | %s%n",
                        r.getId(), r.getRequestType(), r.getBookTitle(),
                        r.getStatus().getDisplayName(), r.getTrackingStepDescription()));
            }

            report.append("\nRATINGS (").append(ratings.size()).append(" records)\n");
            report.append("----------------------------------------------------\n");
            for (Rating r : ratings) {
                report.append(String.format("  [%s] %.1f★ by %s for seller %s%n",
                        r.getId(), r.getRating(), r.getReviewerName(), r.getSellerId()));
            }

            // convert to utf8 bytes and write
            byte[] reportBytes = report.toString().getBytes("UTF-8");
            fos.write(reportBytes);
            fos.flush();

            System.out.println("[SUCCESS] Data report exported to: " + reportFile);
            System.out.printf("  Report size: %d bytes (%d characters)%n",
                    reportBytes.length, report.length());
        }
    }

    // saare saved data files delete krdo reset ke time
    public static Map<String, LinkedHashSet<String>> loadWishlists() throws IOException {
        Map<String, LinkedHashSet<String>> wishlists = new java.util.HashMap<>();
        File file = new File(WISHLIST_FILE);
        if (!file.exists()) return wishlists;

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String header = reader.readLine();
            if (header == null) return wishlists;

            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] f = StringUtils.parseCSVLine(line);
                if (f.length >= 2) {
                    String studentId = f[0].trim();
                    String bookId = f[1].trim();
                    if (!studentId.isEmpty() && !bookId.isEmpty()) {
                        wishlists.computeIfAbsent(studentId, k -> new LinkedHashSet<>()).add(bookId);
                    }
                }
            }
        }
        return wishlists;
    }

    public static List<Message> loadMessages() throws IOException {
        List<Message> messages = new ArrayList<>();
        File file = new File(MESSAGES_FILE);
        if (!file.exists()) return messages;

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String header = reader.readLine();
            if (header == null) return messages;

            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] f = StringUtils.parseCSVLine(line);
                if (f.length >= 7) {
                    messages.add(new Message(
                            f[0].trim(),
                            f[1].trim(),
                            f[2].trim(),
                            f[3].trim(),
                            f[4].trim(),
                            f[5].trim(),
                            Boolean.parseBoolean(f[6].trim())
                    ));
                }
            }
        }
        return messages;
    }

    public static void deleteAllDataFiles() {
        String[] files = {
                STUDENTS_FILE, BOOKS_FILE, REQUESTS_FILE, RATINGS_FILE,
                WISHLIST_FILE, MESSAGES_FILE, METADATA_FILE
        };
        for (String filePath : files) {
            File file = new File(filePath);
            if (file.exists()) {
                file.delete();
            }
        }
    }
}
