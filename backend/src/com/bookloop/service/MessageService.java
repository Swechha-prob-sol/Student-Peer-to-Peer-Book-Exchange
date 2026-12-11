package com.bookloop.service;

import com.bookloop.data.DataStore;
import com.bookloop.model.Message;
import com.bookloop.model.Student;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

// Handles direct peer-to-peer messaging between students.
public class MessageService {
    private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final DataStore store;
    private static int nextMessageIdNum = 504;

    public MessageService(DataStore store) {
        this.store = store;
    }

    public Message sendMessage(String senderId, String receiverId, String bookId, String text) {
        if (senderId == null || receiverId == null) {
            throw new IllegalArgumentException("Sender and receiver IDs are required.");
        }
        Student sender = store.getStudent(senderId);
        Student receiver = store.getStudent(receiverId);
        if (sender == null) {
            throw new IllegalArgumentException("Sender not found: " + senderId);
        }
        if (receiver == null) {
            throw new IllegalArgumentException("Receiver not found: " + receiverId);
        }
        if (sender.getId().equalsIgnoreCase(receiver.getId())) {
            throw new IllegalArgumentException("You cannot send a message to yourself.");
        }
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("Message text cannot be empty.");
        }

        while (hasMessageId("MSG" + nextMessageIdNum)) {
            nextMessageIdNum++;
        }
        String msgId = "MSG" + (nextMessageIdNum++);
        String timestamp = LocalDateTime.now().format(TS_FORMAT);

        Message msg = new Message(
                msgId,
                sender.getId(),
                receiver.getId(),
                bookId != null ? bookId.trim() : "",
                text.trim(),
                timestamp,
                false
        );
        store.addMessage(msg);
        return msg;
    }

    private boolean hasMessageId(String id) {
        for (Message m : store.getAllMessages()) {
            if (id.equalsIgnoreCase(m.getId())) return true;
        }
        return false;
    }

    public List<Message> getInboxForStudent(String studentId) {
        List<Message> inbox = new ArrayList<>();
        if (studentId == null) return inbox;
        for (Message m : store.getAllMessages()) {
            if (studentId.equalsIgnoreCase(m.getReceiverId())) {
                inbox.add(m);
            }
        }
        return inbox;
    }

    public List<Message> getConversation(String studentA, String studentB) {
        List<Message> thread = new ArrayList<>();
        if (studentA == null || studentB == null) return thread;
        for (Message m : store.getAllMessages()) {
            boolean aToB = studentA.equalsIgnoreCase(m.getSenderId()) && studentB.equalsIgnoreCase(m.getReceiverId());
            boolean bToA = studentB.equalsIgnoreCase(m.getSenderId()) && studentA.equalsIgnoreCase(m.getReceiverId());
            if (aToB || bToA) {
                thread.add(m);
            }
        }
        return thread;
    }

    public int markConversationRead(String readerId, String otherStudentId) {
        if (readerId == null || otherStudentId == null) return 0;
        int updated = 0;
        for (Message m : store.getAllMessages()) {
            if (readerId.equalsIgnoreCase(m.getReceiverId())
                    && otherStudentId.equalsIgnoreCase(m.getSenderId())
                    && !m.isRead()) {
                m.setRead(true);
                updated++;
            }
        }
        if (updated > 0) {
            store.syncMarkConversationRead(readerId, otherStudentId);
        }
        return updated;
    }

    public int getUnreadCount(String studentId) {
        if (studentId == null) return 0;
        int count = 0;
        for (Message m : store.getAllMessages()) {
            if (studentId.equalsIgnoreCase(m.getReceiverId()) && !m.isRead()) {
                count++;
            }
        }
        return count;
    }
}
