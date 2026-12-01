package com.bookloop.comparator;

import com.bookloop.model.Book;
import java.util.Comparator;

// sorts books by price high to low, agar same h toh title se sort hoga
public class BookPriceDescendingComparator implements Comparator<Book> {
    @Override
    public int compare(Book b1, Book b2) {
        if (b1 == null && b2 == null) return 0;
        if (b1 == null) return 1;
        if (b2 == null) return -1;
        int priceCompare = Double.compare(b2.getPrice(), b1.getPrice());
        return priceCompare != 0 ? priceCompare : b1.getTitle().compareToIgnoreCase(b2.getTitle());
    }
}
