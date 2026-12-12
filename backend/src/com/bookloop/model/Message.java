package com.bookloop.model;

import com.bookloop.interfaces.Displayable;
import java.util.Objects;

// do students ke beech direct message represent karta hai (kisi book listing ke regarding)
public class Message implements Displayable {
    private static int messageCounter = 500;

    private String id;
    private String senderId;
    private String receiverId;
    private String bookId;
    private String text;
    private String timestamp;
    private boolean read;

    public Message() {
        this("MSG" + (++messageCounter), "STU101", "STU102", "", "", "2026-11-01 10:00", false);
    }

    public Message(String id, String senderId, String receiverId, String bookId,
                   String text, String timestamp, boolean read) {
        this.id = (id != null && !id.trim().isEmpty()) ? id.trim() : "MSG" + (++messageCounter);
        this.senderId = senderId != null ? senderId.trim() : "";
        this.receiverId = receiverId != null ? receiverId.trim() : "";
        this.bookId = bookId != null ? bookId.trim() : "";
        this.text = text != null ? text.trim() : "";
        this.timestamp = timestamp != null ? timestamp.trim() : "";
        this.read = read;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getSenderId() {
        return senderId;
    }

    public void setSenderId(String senderId) {
        this.senderId = senderId;
    }

    public String getReceiverId() {
        return receiverId;
    }

    public void setReceiverId(String receiverId) {
        this.receiverId = receiverId;
    }

    public String getBookId() {
        return bookId;
    }

    public void setBookId(String bookId) {
        this.bookId = bookId;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text != null ? text.trim() : "";
    }

    public String getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
    }

    public boolean isRead() {
        return read;
    }

    public void setRead(boolean read) {
        this.read = read;
    }

    @Override
    public void displayDetails() {
        String readTag = read ? "Read" : "Unread";
        String bookRef = (bookId != null && !bookId.isEmpty()) ? " [Book: " + bookId + "]" : "";
        System.out.printf("  [%s] (%s) %s -> %s%s (%s)%n", id, readTag, senderId, receiverId, bookRef, timestamp);
        System.out.printf("    \"%s\"%n", text);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Message message = (Message) o;
        return Objects.equals(id, message.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return String.format("[%s] %s -> %s: %s (%s)", id, senderId, receiverId, text, timestamp);
    }
}
