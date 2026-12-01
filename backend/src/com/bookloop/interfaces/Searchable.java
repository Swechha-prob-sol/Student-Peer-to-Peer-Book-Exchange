package com.bookloop.interfaces;

// interface for searchng items by keyword, subject ya semester
public interface Searchable {

    boolean matchesKeyword(String keyword);

    boolean matchesSubject(String subject);

    boolean matchesSemester(int semester);
}
