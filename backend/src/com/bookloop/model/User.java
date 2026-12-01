package com.bookloop.model;

import com.bookloop.interfaces.Displayable;
import java.util.Objects;

// parent class for users registered on platform
public abstract class User implements Displayable {
    private static int userCounter = 100;

    private String id;
    private String name;
    private String email;
    private String phone;
    private String joinedDate;

    public User() {
        this("USR" + (++userCounter), "Anonymous Student", "student@college.edu", "+91 90000 00000", "2026-01-01");
    }

    public User(String id, String name, String email, String phone, String joinedDate) {
        this.id = id != null ? id.trim() : "USR" + (++userCounter);
        this.setName(name);
        this.setEmail(email);
        this.phone = phone != null ? phone.trim() : "+91 90000 00000";
        this.joinedDate = joinedDate != null ? joinedDate : "2026-01-01";
    }

    public abstract void displayProfile();

    public String getId() {
        return id;
    }

    public void setId(String id) {
        if (id != null && !id.trim().isEmpty()) {
            this.id = id.trim();
        }
    }

    public String getName() {
        return name;
    }

    public final void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            this.name = "Unknown Student";
        } else {
            this.name = name.trim();
        }
    }

    public String getEmail() {
        return email;
    }

    public final void setEmail(String email) {
        if (email != null && email.contains("@") && email.contains(".")) {
            this.email = email.trim().toLowerCase();
        } else {
            this.email = "student@college.edu";
        }
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getJoinedDate() {
        return joinedDate;
    }

    public void setJoinedDate(String joinedDate) {
        this.joinedDate = joinedDate;
    }

    // basic email format chcek krne ka helper
    public static boolean isValidCollegeEmail(String email) {
        return email != null && email.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,6}$");
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        User user = (User) o;
        return Objects.equals(id, user.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "User [ID=" + id + ", Name=" + name + ", Email=" + email + "]";
    }
}
