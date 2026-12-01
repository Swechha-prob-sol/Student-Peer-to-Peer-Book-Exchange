package com.bookloop.interfaces;

// common interface console pe details print krne ke liye
public interface Displayable {

    void displayDetails();

    default void printDivider() {
        System.out.println("--------------------------------------------------------------------------------");
    }

    default void printHeader(String title) {
        System.out.println("\n=== " + title + " ===");
    }
}
