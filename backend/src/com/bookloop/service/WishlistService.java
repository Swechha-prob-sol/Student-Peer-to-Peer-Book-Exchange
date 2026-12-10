package com.bookloop.service;

import com.bookloop.data.DataStore;
import com.bookloop.model.Book;
import com.bookloop.model.Student;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

// Manages per-student book wishlists and book watcher lookups.
public class WishlistService {
    private final DataStore store;

    public WishlistService(DataStore store) {
        this.store = store;
    }

    public boolean addToWishlist(String studentId, String bookId) {
        Student student = store.getStudent(studentId);
        if (student == null) {
            throw new IllegalArgumentException("Student not found: " + studentId);
        }
        Book book = store.getBook(bookId);
        if (book == null) {
            throw new IllegalArgumentException("Book not found: " + bookId);
        }
        if (book.getSellerId().equalsIgnoreCase(student.getId())) {
            throw new IllegalArgumentException("You cannot add your own listed book to your wishlist.");
        }
        return store.addToWishlist(student.getId(), book.getId());
    }

    public boolean removeFromWishlist(String studentId, String bookId) {
        if (studentId == null || bookId == null) return false;
        return store.removeFromWishlist(studentId, bookId);
    }

    public boolean isInWishlist(String studentId, String bookId) {
        if (studentId == null || bookId == null) return false;
        return store.getWishlistBookIds(studentId).contains(bookId.trim());
    }

    public List<Book> getWishlistBooks(String studentId) {
        Set<String> bookIds = store.getWishlistBookIds(studentId);
        List<Book> books = new ArrayList<>();
        for (String bookId : bookIds) {
            Book book = store.getBook(bookId);
            if (book != null) {
                books.add(book);
            }
        }
        return books;
    }

    public List<Student> getWatchersForBook(String bookId) {
        List<String> watcherIds = store.getWatchersForBook(bookId);
        List<Student> watchers = new ArrayList<>();
        for (String id : watcherIds) {
            Student student = store.getStudent(id);
            if (student != null) {
                watchers.add(student);
            }
        }
        return watchers;
    }
}
