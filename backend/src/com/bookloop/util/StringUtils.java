package com.bookloop.util;

// string formatting, csv parsing aur table print karne ke helpers
public class StringUtils {

    public static void demonstrateStringPoolAndImmutability() {
        System.out.println("\n--- STRING POOL & IMMUTABILITY DEMONSTRATION ---");

        String s1 = "BookLoop";
        String s2 = "BookLoop";
        String s3 = new String("BookLoop");

        System.out.println("s1 == s2 (both from String Pool):      " + (s1 == s2));
        System.out.println("s1 == s3 (s3 is new String on heap):   " + (s1 == s3));
        System.out.println("s1.equals(s3) (content comparison):    " + s1.equals(s3));

        String s4 = s3.intern();
        System.out.println("s1 == s3.intern() (interned to Pool):  " + (s1 == s4));

        String original = "Student Exchange";
        String upper = original.toUpperCase();
        String replaced = original.replace("Student", "Peer");
        System.out.println("\nOriginal string (unchanged):   \"" + original + "\"");
        System.out.println("After toUpperCase() (new obj): \"" + upper + "\"");
        System.out.println("After replace() (new obj):     \"" + replaced + "\"");
        System.out.println("Original still same?           " + "Student Exchange".equals(original));
    }

    public static void demonstrateStringComparison(String a, String b) {
        System.out.println("\n--- STRING COMPARISON: \"" + a + "\" vs \"" + b + "\" ---");
        System.out.println("  equals():           " + a.equals(b));
        System.out.println("  equalsIgnoreCase(): " + a.equalsIgnoreCase(b));
        System.out.println("  compareTo():        " + a.compareTo(b) + " (0=equal, <0=before, >0=after)");
        System.out.println("  == (reference):     " + (a == b));
    }

    public static boolean containsIgnoreCase(String source, String target) {
        if (source == null || target == null) return false;
        return source.toLowerCase().contains(target.toLowerCase());
    }

    public static int findKeyword(String text, String keyword) {
        if (text == null || keyword == null) return -1;
        return text.toLowerCase().indexOf(keyword.toLowerCase());
    }

    // formats one book row cleanly for console output
    public static String formatBookListing(String id, String title, String author,
                                           int semester, double price, String status) {
        String shortTitle = title.length() > 30 ? title.substring(0, 27) + "..." : title;
        String shortAuthor = author.length() > 18 ? author.substring(0, 15) + "..." : author;

        return String.format("%-7s | %-30s | %-18s | Sem %-2d | Rs.%-7.0f | %s",
                id, shortTitle.trim(), shortAuthor.trim(), semester, price, status.toUpperCase());
    }

    // student profile ek line me format krta h
    public static String formatStudentSummary(String name, String college, String dept,
                                               int semester, double rating) {
        String[] nameParts = name.split(" ");
        String firstName = nameParts[0];

        String fullDept = String.join(" - ", dept, "Semester " + semester);

        return String.format("%s (%s) | %s | Rating: %.1f★", firstName, college, fullDept, rating);
    }

    // isbn clean & check krta h (10 or 13 digit)
    public static String formatISBN(String isbn) {
        if (isbn == null || isbn.trim().isEmpty() || "N/A".equalsIgnoreCase(isbn.trim())) {
            return "N/A";
        }
        String cleaned = isbn.replace("-", "").replace(" ", "").trim();
        if (cleaned.matches("\\d{10}") || cleaned.matches("\\d{13}")) {
            return isbn.trim();
        }
        return isbn.trim(); // non-standard hua toh waise hi wapas bhej do
    }

    // basic email format validation
    public static boolean isValidEmail(String email) {
        if (email == null || email.trim().isEmpty()) return false;
        email = email.trim().toLowerCase();

        int atIndex = email.indexOf('@');
        if (atIndex <= 0 || atIndex != email.lastIndexOf('@')) return false;

        String domain = email.substring(atIndex + 1);
        return domain.contains(".") && !domain.startsWith(".") && !domain.endsWith(".");
    }

    // 10-12 digit phone number check
    public static boolean isValidPhone(String phone) {
        if (phone == null || phone.trim().isEmpty()) return false;
        String cleaned = phone.replace(" ", "").replace("-", "").replace("+", "").trim();
        return cleaned.matches("\\d{10,12}");
    }

    // box format me book report string banata h
    public static String buildBookReport(String title, String author, String subject,
                                          int semester, double price, String condition) {
        StringBuilder sb = new StringBuilder(256);
        sb.append("╔══════════════════════════════════════════════╗\n");
        sb.append("║           BOOK DETAIL REPORT                ║\n");
        sb.append("╠══════════════════════════════════════════════╣\n");
        sb.append("║ Title:     ").append(title).append("\n");
        sb.append("║ Author:    ").append(author).append("\n");
        sb.append("║ Subject:   ").append(subject).append("\n");
        sb.append("║ Semester:  ").append(semester).append("\n");
        sb.append("║ Price:     Rs.").append(String.format("%.2f", price)).append("\n");
        sb.append("║ Condition: ").append(condition).append("\n");
        sb.append("╚══════════════════════════════════════════════╝");

        return sb.toString();
    }

    public static String buildCSVLine(String... fields) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) sb.append(",");
            sb.append(escapeCSV(fields[i]));
        }
        return sb.toString();
    }

    // thread-safe activity log string using StringBuffer
    public static String buildActivityLogEntry(String timestamp, String action,
                                                String userId, String details) {
        StringBuffer sbuf = new StringBuffer(128);
        sbuf.append("[").append(timestamp).append("] ");
        sbuf.append(action.toUpperCase()).append(" | ");
        sbuf.append("User: ").append(userId).append(" | ");
        sbuf.append(details);
        return sbuf.toString();
    }

    // shared buffer search history rakhne k liye
    public static StringBuffer sharedSearchHistoryBuffer = new StringBuffer();

    public static synchronized void appendSearchToHistory(String keyword) {
        sharedSearchHistoryBuffer.append("[").append(System.currentTimeMillis())
                .append("] Searched: ").append(keyword).append("\n");
    }

    // wrapper class demo examples
    public static void demonstrateWrapperClasses() {
        System.out.println("\n--- WRAPPER CLASSES & PARSING DEMONSTRATION ---");

        int primitiveInt = 42;
        Integer wrappedInt = primitiveInt;
        System.out.println("Auto-boxing int -> Integer: " + wrappedInt);

        double unboxedDouble = Double.valueOf(99.99);
        System.out.println("Auto-unboxing Double -> double: " + unboxedDouble);

        String priceStr = "450";
        String semesterStr = "5";
        String ratingStr = "4.8";
        String availableStr = "true";

        Integer parsedPrice = Integer.parseInt(priceStr);
        System.out.println("Integer.parseInt(\"" + priceStr + "\"): " + parsedPrice);

        Integer semesterObj = Integer.valueOf(semesterStr);
        System.out.println("Integer.valueOf(\"" + semesterStr + "\"): " + semesterObj);

        Double parsedRating = Double.parseDouble(ratingStr);
        System.out.println("Double.parseDouble(\"" + ratingStr + "\"): " + parsedRating);

        Boolean isAvailable = Boolean.parseBoolean(availableStr);
        System.out.println("Boolean.parseBoolean(\"" + availableStr + "\"): " + isAvailable);

        System.out.println("Integer.MAX_VALUE: " + Integer.MAX_VALUE);
        System.out.println("Double.MIN_VALUE:  " + Double.MIN_VALUE);
        System.out.println("Integer.toBinaryString(42): " + Integer.toBinaryString(42));
        System.out.println("Integer.toHexString(255):   " + Integer.toHexString(255));

        System.out.println("Integer.compare(10, 20): " + Integer.compare(10, 20));
        System.out.println("Double.compare(4.5, 4.5): " + Double.compare(4.5, 4.5));
    }

    // parse int safely without crashing
    public static int safeParseInt(String value, int defaultValue) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException | NullPointerException e) {
            return defaultValue;
        }
    }

    public static double safeParseDouble(String value, double defaultValue) {
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException | NullPointerException e) {
            return defaultValue;
        }
    }

    public static boolean safeParseBoolean(String value) {
        return Boolean.parseBoolean(value != null ? value.trim() : "false");
    }

    public static int extractNumericSuffix(String id, String prefix, int fallback) {
        if (id == null || prefix == null || !id.startsWith(prefix)) {
            return fallback;
        }
        return safeParseInt(id.substring(prefix.length()), fallback);
    }

    // 2D array matrix banata h (semesters x categories)
    public static String[][] buildSemesterSubjectMatrix(java.util.List<com.bookloop.model.Book> books) {
        String[] categories = {"Computer Science", "Electronics", "Mathematics",
                               "Data Science", "Mechanical", "Other"};
        // row 0 header hai, 1..8 sems
        String[][] matrix = new String[9][categories.length + 1];

        matrix[0][0] = "Semester";
        for (int c = 0; c < categories.length; c++) {
            matrix[0][c + 1] = categories[c];
        }

        int[][] counts = new int[8][categories.length];
        for (com.bookloop.model.Book book : books) {
            int semIdx = book.getSemester() - 1;
            if (semIdx < 0 || semIdx >= 8) continue;

            String cat = book.getCategory();
            int catIdx = categories.length - 1; // match na ho toh Other me daal do
            for (int c = 0; c < categories.length - 1; c++) {
                if (categories[c].equalsIgnoreCase(cat)) {
                    catIdx = c;
                    break;
                }
            }
            counts[semIdx][catIdx]++;
        }

        for (int s = 0; s < 8; s++) {
            matrix[s + 1][0] = "Sem " + (s + 1);
            for (int c = 0; c < categories.length; c++) {
                matrix[s + 1][c + 1] = String.valueOf(counts[s][c]);
            }
        }

        return matrix;
    }

    // 2d array ko table jaisa print krta h
    public static void printMatrix(String[][] matrix) {
        if (matrix == null || matrix.length == 0) return;

        // max width per col nikal lo
        int cols = matrix[0].length;
        int[] widths = new int[cols];
        for (String[] row : matrix) {
            for (int c = 0; c < Math.min(row.length, cols); c++) {
                if (row[c] != null && row[c].length() > widths[c]) {
                    widths[c] = row[c].length();
                }
            }
        }

        StringBuilder divider = new StringBuilder("+");
        for (int w : widths) {
            for (int i = 0; i < w + 2; i++) divider.append("-");
            divider.append("+");
        }

        System.out.println(divider);
        for (int r = 0; r < matrix.length; r++) {
            StringBuilder line = new StringBuilder("|");
            for (int c = 0; c < cols; c++) {
                String cell = (c < matrix[r].length && matrix[r][c] != null) ? matrix[r][c] : "";
                line.append(String.format(" %-" + widths[c] + "s |", cell));
            }
            System.out.println(line);
            if (r == 0) System.out.println(divider);
        }
        System.out.println(divider);
    }

    public static String escapeCSV(String field) {
        if (field == null) return "";
        if (field.contains(",") || field.contains("\"") || field.contains("\n") || field.contains("\r")) {
            return "\"" + field.replace("\"", "\"\"") + "\"";
        }
        return field;
    }

    // csv row parse krta h quotes handle krke
    public static String[] parseCSVLine(String line) {
        if (line == null || line.isEmpty()) return new String[0];
        java.util.List<String> fields = new java.util.ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++; // skip next quote
                    } else {
                        inQuotes = false;
                    }
                } else {
                    current.append(c);
                }
            } else {
                if (c == '"') {
                    inQuotes = true;
                } else if (c == ',') {
                    fields.add(current.toString());
                    current.setLength(0);
                } else {
                    current.append(c);
                }
            }
        }
        fields.add(current.toString());
        return fields.toArray(new String[0]);
    }
}
