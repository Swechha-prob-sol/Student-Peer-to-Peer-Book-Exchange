package com.bookloop.service;

import com.bookloop.data.DataStore;
import com.bookloop.model.*;
import com.bookloop.util.StringUtils;
import com.bookloop.util.ValidationUtil;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

// buy aur exchange requests ke 5 steps manage krta h
public class ExchangeService {
    public static final int DEFAULT_NEXT_ID = 307;
    private final DataStore store;
    private static int nextRequestIdNum = DEFAULT_NEXT_ID;

    public ExchangeService(DataStore store) {
        this.store = store;
    }

    public static synchronized int getNextRequestIdNum() {
        return nextRequestIdNum;
    }

    public static synchronized void setNextRequestIdNum(int nextId) {
        nextRequestIdNum = Math.max(DEFAULT_NEXT_ID, nextId);
    }

    public static synchronized void resetIdCounter() {
        nextRequestIdNum = DEFAULT_NEXT_ID;
    }

    public static synchronized void syncIdCounter(Collection<ExchangeRequest> requests) {
        int maxNum = DEFAULT_NEXT_ID - 1;
        if (requests != null) {
            for (ExchangeRequest r : requests) {
                if (r != null) {
                    maxNum = Math.max(maxNum, StringUtils.extractNumericSuffix(r.getId(), "REQ", maxNum));
                }
            }
        }
        nextRequestIdNum = Math.max(nextRequestIdNum, maxNum + 1);
    }

    private static synchronized String allocateNextRequestId(DataStore store) {
        while (store.getRequest("REQ" + nextRequestIdNum) != null) {
            nextRequestIdNum++;
        }
        return "REQ" + (nextRequestIdNum++);
    }

    // student jab seller ko buy/exchange req bhejta h
    public ExchangeRequest createRequest(String bookId, Student requester, String requestType,
                                         String offeredBookId, String notes) {
        if (requester == null) {
            throw new IllegalArgumentException("Requester must be a valid registered student.");
        }
        synchronized (store) {
            Book book = store.getBook(bookId);
            if (book == null) {
                throw new IllegalArgumentException("The requested book does not exist: " + bookId);
            }
            if (!book.isAvailable()) {
                throw new IllegalStateException("Book is currently unavailable for requests: " + book.getStatus());
            }

            // khud ki book pe req nhi dal skte + basic checks
            ValidationUtil.validateExchangeRequest(
                    bookId, book.getSellerId(), requester.getId(), requestType, offeredBookId);

            String offeredTitle = "";
            if ("Exchange".equalsIgnoreCase(requestType) && offeredBookId != null && !offeredBookId.trim().isEmpty()) {
                Book offered = store.getBook(offeredBookId.trim());
                if (offered == null) {
                    throw new IllegalArgumentException("Offered exchange book does not exist: " + offeredBookId);
                }
                if (!offered.getSellerId().equalsIgnoreCase(requester.getId())) {
                    throw new SecurityException("You can only offer books that belong to your personal listings.");
                }
                offeredTitle = offered.getTitle();
            }

            String requestId = allocateNextRequestId(store);
            String date = LocalDate.now().toString();

            ExchangeRequest request = new ExchangeRequest(
                    requestId, book.getId(), book.getTitle(), book.getPrice(),
                    book.getSellerId(), book.getSellerName(), requester.getId(),
                    requester.getName(), requestType, offeredBookId, offeredTitle,
                    date, RequestStatus.PENDING, ExchangeRequest.STEP_REQUEST_SENT, notes
            );

            store.addRequest(request);
            return request;
        }
    }

    public boolean acceptRequest(String requestId, String sellerId) {
        ExchangeRequest request;
        synchronized (store) {
            request = store.getRequest(requestId);
            if (request == null) return false;
            if (!request.getSellerId().equalsIgnoreCase(sellerId)) {
                throw new SecurityException("Unauthorized: Only the seller can accept this request.");
            }
            if (request.getStatus() != RequestStatus.PENDING) {
                throw new IllegalStateException("Only pending requests can be accepted.");
            }

            Book book = store.getBook(request.getBookId());
            if (book == null || !book.isAvailable()) {
                throw new IllegalStateException("Cannot accept request: target book is no longer Active.");
            }

            request.processStatusUpdate(RequestStatus.ACCEPTED);
            request.setTrackingStep(ExchangeRequest.STEP_ACCEPTED);
            book.setStatus("Pending");
            store.syncAcceptRequest(request, book);

            store.logActivity("Request [" + requestId + "] accepted by seller " + request.getSellerName());
        }

        store.publishNotification("REQUEST_ACCEPTED", request.getRequesterId(), request.getBookId(),
                "Your " + request.getRequestType() + " request [" + request.getId()
                + "] for \"" + request.getBookTitle() + "\" was accepted by " + request.getSellerName() + ".");
        return true;
    }

    public boolean rejectRequest(String requestId, String sellerId) {
        synchronized (store) {
            ExchangeRequest request = store.getRequest(requestId);
            if (request == null) return false;
            if (!request.getSellerId().equalsIgnoreCase(sellerId)) {
                throw new SecurityException("Unauthorized: Only the seller can reject this request.");
            }
            if (request.getStatus() != RequestStatus.PENDING) {
                throw new IllegalStateException("Only pending requests can be rejected.");
            }

            request.processStatusUpdate(RequestStatus.REJECTED);
            store.updateRequest(request);
            store.logActivity("Request [" + requestId + "] rejected by seller.");
            return true;
        }
    }

    public boolean cancelRequest(String requestId, String requesterId) {
        Book reactivatedBook = null;
        List<String> watchers = Collections.emptyList();
        synchronized (store) {
            ExchangeRequest request = store.getRequest(requestId);
            if (request == null) return false;
            if (!request.getRequesterId().equalsIgnoreCase(requesterId)) {
                throw new SecurityException("Unauthorized: You can only cancel requests you created.");
            }
            if (request.getStatus() == RequestStatus.COMPLETED) {
                throw new IllegalStateException("Cannot cancel a completed transaction.");
            }

            boolean wasAccepted = (request.getStatus() == RequestStatus.ACCEPTED);
            request.processStatusUpdate(RequestStatus.CANCELLED);
            if (wasAccepted) {
                Book book = store.getBook(request.getBookId());
                if (book != null && "Pending".equalsIgnoreCase(book.getStatus())) {
                    book.setStatus("Active");
                    reactivatedBook = book;
                    watchers = store.getWatchersForBook(book.getId());
                }
            }
            store.syncCancelRequest(request, reactivatedBook);
            store.logActivity("Request [" + requestId + "] cancelled by requester.");
        }

        if (reactivatedBook != null) {
            if (!watchers.isEmpty()) {
                for (String watcherId : watchers) {
                    store.publishNotification("BOOK_REACTIVATED", watcherId, reactivatedBook.getId(),
                            "Wishlist book [" + reactivatedBook.getId() + "] \""
                            + reactivatedBook.getTitle() + "\" is Active again!");
                }
            } else {
                store.publishNotification("BOOK_REACTIVATED", "ALL", reactivatedBook.getId(),
                        "Book [" + reactivatedBook.getId() + "] \"" + reactivatedBook.getTitle()
                        + "\" became Active again after request cancellation.");
            }
        }
        return true;
    }

    public boolean advanceStage(String requestId) {
        ExchangeRequest request;
        boolean advanced;
        boolean completedNow = false;
        synchronized (store) {
            request = store.getRequest(requestId);
            if (request == null) return false;

            advanced = request.advanceTrackingStep();
            if (advanced && request.getTrackingStep() == ExchangeRequest.STEP_COMPLETED) {
                completedNow = true;
                boolean isExchange = "Exchange".equalsIgnoreCase(request.getRequestType());
                Book book = store.getBook(request.getBookId());
                if (book != null) {
                    book.setStatus(isExchange ? "Exchanged" : "Sold");
                }
                Student seller = store.getStudent(request.getSellerId());
                if (seller != null) {
                    if (isExchange) {
                        seller.incrementBooksExchanged();
                    } else {
                        seller.incrementBooksSold();
                    }
                }
                Book offeredBook = null;
                Student requester = null;
                if (isExchange) {
                    if (request.getOfferedBookId() != null && !request.getOfferedBookId().trim().isEmpty()) {
                        offeredBook = store.getBook(request.getOfferedBookId());
                        if (offeredBook != null) {
                            offeredBook.setStatus("Exchanged");
                        }
                    }
                    requester = store.getStudent(request.getRequesterId());
                    if (requester != null) {
                        requester.incrementBooksExchanged();
                    }
                }
                store.syncCompleteExchange(request, book, offeredBook, seller, requester);
            } else if (advanced) {
                store.updateRequest(request);
            }
        }

        if (completedNow) {
            store.publishNotification("EXCHANGE_COMPLETED", request.getRequesterId(), request.getBookId(),
                    "Transaction [" + request.getId() + "] for \"" + request.getBookTitle() + "\" is completed!");
            store.publishNotification("EXCHANGE_COMPLETED", request.getSellerId(), request.getBookId(),
                    "Transaction [" + request.getId() + "] with " + request.getRequesterName()
                    + " for \"" + request.getBookTitle() + "\" is completed!");
        }
        return advanced;
    }

    public List<ExchangeRequest> getPriorityPendingRequests(String sellerId) {
        Comparator<ExchangeRequest> priorityComparator = (r1, r2) -> {
            boolean r1Exchange = "Exchange".equalsIgnoreCase(r1.getRequestType());
            boolean r2Exchange = "Exchange".equalsIgnoreCase(r2.getRequestType());
            if (r1Exchange != r2Exchange) {
                return r1Exchange ? -1 : 1;
            }
            Student s1 = store.getStudent(r1.getRequesterId());
            Student s2 = store.getStudent(r2.getRequesterId());
            double rating1 = (s1 != null) ? s1.getRating() : 0.0;
            double rating2 = (s2 != null) ? s2.getRating() : 0.0;
            int ratingCmp = Double.compare(rating2, rating1);
            if (ratingCmp != 0) {
                return ratingCmp;
            }
            return r1.getRequestDate().compareTo(r2.getRequestDate());
        };

        PriorityQueue<ExchangeRequest> queue = new PriorityQueue<>(priorityComparator);
        for (ExchangeRequest req : store.getRequestsForSeller(sellerId)) {
            if (req.getStatus() == RequestStatus.PENDING) {
                queue.offer(req);
            }
        }

        List<ExchangeRequest> ranked = new ArrayList<>();
        while (!queue.isEmpty()) {
            ranked.add(queue.poll());
        }
        return ranked;
    }

    public int purgeClosedRequests(String studentId) {
        return store.purgeClosedRequests(studentId);
    }

    public List<ExchangeRequest> getReceivedRequests(String sellerId) {
        return store.getRequestsForSeller(sellerId);
    }

    public List<ExchangeRequest> getSentRequests(String requesterId) {
        return store.getRequestsByRequester(requesterId);
    }

    public List<ExchangeRequest> getAllRequests() {
        return store.getAllRequests();
    }

    public ExchangeRequest getRequestById(String id) {
        return store.getRequest(id);
    }
}
