package com.bookloop.interfaces;

/**
 * Contract for catalog items that can be searched by keyword, subject, or semester.
 */
public interface Searchable {

    boolean matchesKeyword(String keyword);

    boolean matchesSubject(String subject);

    boolean matchesSemester(int semester);
}
