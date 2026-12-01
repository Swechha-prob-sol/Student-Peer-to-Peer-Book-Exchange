package com.bookloop.interfaces;

/**
 * Contract for entities that can print formatted details to the console.
 */
public interface Displayable {

    void displayDetails();

    default void printDivider() {
        System.out.println("--------------------------------------------------------------------------------");
    }

    default void printHeader(String title) {
        System.out.println("\n=== " + title + " ===");
    }
}
