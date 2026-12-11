package com.bookloop.persistence;

import com.bookloop.data.DataStore;
import com.bookloop.exception.ValidationException;
import com.bookloop.model.Book;
import com.bookloop.model.Condition;
import com.bookloop.model.ListingType;
import com.bookloop.model.Student;
import com.bookloop.service.BookService;
import com.bookloop.util.StringUtils;
import com.bookloop.util.ValidationUtil;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Bulk-imports validated {@link Book} listings from CSV files using {@link FileReader},
 * {@link BufferedReader} ({@code try-with-resources}), {@link StringUtils#parseCSVLine(String)},
 * and row-by-row {@link ValidationUtil} checks, persisting valid records to {@link DataStore}
 * and MySQL (when connected).
 */
public class CsvImportService {

    /**
     * Summary of a bulk CSV import run, including per-line validation errors.
     */
    public static final class ImportResult {
        private final String sourceFile;
        private final int totalRowsProcessed;
        private final int importedCount;
        private final int skippedDuplicateCount;
        private final List<String> errorMessages;
        private final List<Book> importedBooks;

        public ImportResult(String sourceFile, int totalRowsProcessed, int importedCount,
                            int skippedDuplicateCount, List<String> errorMessages, List<Book> importedBooks) {
            this.sourceFile = sourceFile;
            this.totalRowsProcessed = totalRowsProcessed;
            this.importedCount = importedCount;
            this.skippedDuplicateCount = skippedDuplicateCount;
            this.errorMessages = Collections.unmodifiableList(new ArrayList<>(errorMessages));
            this.importedBooks = Collections.unmodifiableList(new ArrayList<>(importedBooks));
        }

        public String getSourceFile() {
            return sourceFile;
        }

        public int getTotalRowsProcessed() {
            return totalRowsProcessed;
        }

        public int getImportedCount() {
            return importedCount;
        }

        public int getSkippedDuplicateCount() {
            return skippedDuplicateCount;
        }

        public List<String> getErrorMessages() {
            return errorMessages;
        }

        public List<Book> getImportedBooks() {
            return importedBooks;
        }

        public boolean hasErrors() {
            return !errorMessages.isEmpty();
        }

        @Override
        public String toString() {
            return String.format("[IMPORT] %s -> Imported: %d | Skipped Duplicates: %d | Errors: %d (Processed %d row(s))",
                    sourceFile, importedCount, skippedDuplicateCount, errorMessages.size(), totalRowsProcessed);
        }
    }

    public ImportResult importBooksFromCsv(String filePath, DataStore store) throws IOException {
        return importBooksFromCsv(filePath, store, null);
    }

    /**
     * Reads and validates book records from {@code filePath}.
     * Supported header columns (case-insensitive): {@code id} / {@code book_id} (optional),
     * {@code title}, {@code author}, {@code isbn}, {@code subject}, {@code category},
     * {@code semester}, {@code edition}, {@code condition} / {@code book_condition},
     * {@code price} / {@code price_inr}, {@code listingType} / {@code listing_type},
     * {@code preferredExchange} / {@code preferred_exchange}, {@code description},
     * {@code sellerId} / {@code seller_id}.
     * Headerless CSVs are parsed as {@code title,author,isbn,subject,category,semester,edition,condition,price,listingType,preferredExchange,description,sellerId}.
     */
    public ImportResult importBooksFromCsv(String filePath, DataStore store, Student defaultSeller) throws IOException {
        if (filePath == null || filePath.trim().isEmpty()) {
            throw new IllegalArgumentException("CSV file path cannot be empty.");
        }
        if (store == null) {
            throw new IllegalArgumentException("DataStore cannot be null.");
        }

        File file = new File(filePath.trim());
        if (!file.exists() || !file.isFile()) {
            throw new FileNotFoundException("CSV import file not found: " + file.getPath());
        }

        int totalRows = 0;
        int importedCount = 0;
        int skippedDuplicateCount = 0;
        List<String> errorMessages = new ArrayList<>();
        List<Book> importedBooks = new ArrayList<>();

        Map<String, Integer> headerMap = null;
        int lineNumber = 0;

        try (FileReader fileReader = new FileReader(file);
             BufferedReader reader = new BufferedReader(fileReader)) {

            String line;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (line.trim().isEmpty() || line.trim().startsWith("#")) {
                    continue;
                }

                String[] fields = StringUtils.parseCSVLine(line);
                if (headerMap == null && isHeaderRow(fields)) {
                    headerMap = buildHeaderMap(fields);
                    continue;
                }

                if (headerMap == null) {
                    headerMap = defaultPositionalHeaderMap();
                }

                totalRows++;
                try {
                    Book parsed = parseAndValidateRow(fields, headerMap, store, defaultSeller, lineNumber);
                    synchronized (store) {
                        if (isDuplicateBook(store, parsed)) {
                            skippedDuplicateCount++;
                            continue;
                        }
                        if (parsed.getId() == null || parsed.getId().isEmpty()) {
                            parsed.setId(BookService.allocateNextBookId(store));
                        }
                        store.addBook(parsed);
                    }
                    importedBooks.add(parsed);
                    importedCount++;
                } catch (IllegalArgumentException e) {
                    errorMessages.add("Line " + lineNumber + ": " + e.getMessage());
                }
            }
        }

        if (importedCount > 0) {
            store.logActivity("Bulk CSV import added " + importedCount + " book(s) from " + file.getName()
                    + " (duplicates skipped: " + skippedDuplicateCount + ", errors: " + errorMessages.size() + ").");
        }

        return new ImportResult(file.getName(), totalRows, importedCount,
                skippedDuplicateCount, errorMessages, importedBooks);
    }

    private boolean isHeaderRow(String[] fields) {
        boolean hasTitle = false;
        boolean hasAuthor = false;
        for (String f : fields) {
            String norm = normalizeKey(f);
            if ("title".equals(norm)) hasTitle = true;
            if ("author".equals(norm)) hasAuthor = true;
        }
        return hasTitle && hasAuthor;
    }

    private Map<String, Integer> buildHeaderMap(String[] fields) {
        Map<String, Integer> map = new HashMap<>();
        for (int i = 0; i < fields.length; i++) {
            String norm = normalizeKey(fields[i]);
            if ("bookid".equals(norm)) norm = "id";
            if ("bookcondition".equals(norm)) norm = "condition";
            if ("priceinr".equals(norm)) norm = "price";
            if (!norm.isEmpty()) {
                map.putIfAbsent(norm, i);
            }
        }
        return map;
    }

    private Map<String, Integer> defaultPositionalHeaderMap() {
        Map<String, Integer> map = new HashMap<>();
        map.put("title", 0);
        map.put("author", 1);
        map.put("isbn", 2);
        map.put("subject", 3);
        map.put("category", 4);
        map.put("semester", 5);
        map.put("edition", 6);
        map.put("condition", 7);
        map.put("price", 8);
        map.put("listingtype", 9);
        map.put("preferredexchange", 10);
        map.put("description", 11);
        map.put("sellerid", 12);
        return map;
    }

    private String normalizeKey(String key) {
        if (key == null) return "";
        return key.trim().toLowerCase().replace("_", "").replace(" ", "").replace("-", "");
    }

    private String getColumn(String[] fields, Map<String, Integer> map, String key) {
        Integer idx = map.get(key);
        if (idx == null || idx < 0 || idx >= fields.length) {
            return "";
        }
        return fields[idx] != null ? fields[idx].trim() : "";
    }

    private Book parseAndValidateRow(String[] fields, Map<String, Integer> headerMap,
                                     DataStore store, Student defaultSeller, int lineNumber) {
        if (fields.length < 6) {
            throw new IllegalArgumentException(
                    "Malformed CSV row (expected at least 6 columns, found " + fields.length + ").");
        }

        String explicitId = getColumn(fields, headerMap, "id");
        if (!explicitId.isEmpty()) {
            ValidationUtil.validateBookId(explicitId);
        }

        String title = getColumn(fields, headerMap, "title");
        String author = getColumn(fields, headerMap, "author");
        String isbn = getColumn(fields, headerMap, "isbn");
        String subject = getColumn(fields, headerMap, "subject");
        String category = getColumn(fields, headerMap, "category");
        String semStr = getColumn(fields, headerMap, "semester");
        String edition = getColumn(fields, headerMap, "edition");
        String condStr = getColumn(fields, headerMap, "condition");
        String priceStr = getColumn(fields, headerMap, "price");
        String typeStr = getColumn(fields, headerMap, "listingtype");
        String preferredExchange = getColumn(fields, headerMap, "preferredexchange");
        String description = getColumn(fields, headerMap, "description");
        String sellerId = getColumn(fields, headerMap, "sellerid");
        String status = getColumn(fields, headerMap, "status");
        String dateListed = getColumn(fields, headerMap, "datelisted");

        int semester = ValidationUtil.validateAndParseSemester(semStr);
        double price = ValidationUtil.validateAndParsePrice(priceStr);
        Condition condition = parseConditionStrict(condStr);
        ListingType listingType = parseListingTypeStrict(typeStr);

        ValidationUtil.validateBook(title, author, isbn, subject, semester, price, listingType);

        Student seller = resolveSeller(sellerId, store, defaultSeller);
        String resolvedIsbn = StringUtils.formatISBN(isbn.isEmpty() ? "N/A" : isbn);
        String resolvedCategory = category.isEmpty() ? subject : category;
        String resolvedEdition = edition.isEmpty() ? "Standard Edition" : edition;
        String resolvedDesc = description.isEmpty() ? "Imported academic textbook listing." : description;
        String resolvedStatus = status.isEmpty() ? "Active" : status;
        String resolvedDate = dateListed.isEmpty() ? LocalDate.now().toString() : dateListed;

        return new Book(
                explicitId,
                title,
                author,
                resolvedIsbn,
                subject,
                resolvedCategory,
                semester,
                resolvedEdition,
                condition,
                price,
                listingType,
                preferredExchange,
                resolvedDesc,
                seller.getId(),
                seller.getName(),
                seller.getCollege(),
                seller.getRating(),
                resolvedStatus,
                resolvedDate
        );
    }

    private Condition parseConditionStrict(String text) {
        if (text == null || text.trim().isEmpty()) {
            return Condition.GOOD;
        }
        String normalized = text.trim().replace(" ", "_");
        for (Condition cond : Condition.values()) {
            if (cond.name().equalsIgnoreCase(normalized) || cond.getDisplayName().equalsIgnoreCase(text.trim())) {
                return cond;
            }
        }
        throw new ValidationException("condition", text,
                "Invalid book condition. Expected Like New, Very Good, Good, or Fair.");
    }

    private ListingType parseListingTypeStrict(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw new ValidationException("listingType", text,
                    "Listing type cannot be blank (expected FOR_SALE, FOR_EXCHANGE, or BOTH).");
        }
        String normalized = text.trim().replace(" ", "_");
        for (ListingType type : ListingType.values()) {
            if (type.name().equalsIgnoreCase(normalized) || type.getDisplayName().equalsIgnoreCase(text.trim())) {
                return type;
            }
        }
        throw new ValidationException("listingType", text,
                "Invalid listing type. Expected FOR_SALE, FOR_EXCHANGE, or BOTH.");
    }

    private Student resolveSeller(String sellerId, DataStore store, Student defaultSeller) {
        if (sellerId != null && !sellerId.isEmpty()) {
            Student found = store.getStudent(sellerId);
            if (found == null) {
                throw new ValidationException("sellerId", sellerId, "Seller ID does not exist: " + sellerId);
            }
            return found;
        }
        if (defaultSeller != null) {
            return defaultSeller;
        }
        List<Student> all = store.getAllStudents();
        if (!all.isEmpty()) {
            return all.get(0);
        }
        throw new IllegalArgumentException("No registered seller found for imported book.");
    }

    private boolean isDuplicateBook(DataStore store, Book candidate) {
        if (candidate.getId() != null && !candidate.getId().isEmpty() && store.getBook(candidate.getId()) != null) {
            return true;
        }
        for (Book existing : store.getAllBooks()) {
            if (existing.getTitle().equalsIgnoreCase(candidate.getTitle())
                    && existing.getAuthor().equalsIgnoreCase(candidate.getAuthor())
                    && existing.getSellerId().equalsIgnoreCase(candidate.getSellerId())) {
                return true;
            }
        }
        return false;
    }
}
