package com.bookloop.service;

import com.bookloop.data.DataStore;
import com.bookloop.model.ExchangeRequest;
import com.bookloop.model.Rating;
import com.bookloop.model.RequestStatus;
import com.bookloop.model.Student;
import com.bookloop.util.ValidationUtil;
import java.time.LocalDate;
import java.util.List;

// seller ke ratings aur reviews handle krta h
public class RatingService {
    private final DataStore store;
    private static int nextRatingIdNum = 406;

    public RatingService(DataStore store) {
        this.store = store;
    }

    // seller ko rating + review dene k liye
    public Rating rateSeller(String sellerId, Student reviewer, double score, String comment) {
        if (reviewer == null) {
            throw new IllegalArgumentException("Reviewer must be a registered student.");
        }
        Student seller = store.getStudent(sellerId);
        if (seller == null) {
            throw new IllegalArgumentException("Seller not found with ID: " + sellerId);
        }

        // khud ko rate nhi kr skte aur score 1-5 hona chahiye
        ValidationUtil.validateRating(sellerId, reviewer.getId(), score, comment);

        while (store.getAllRatings().stream().anyMatch(r -> r.getId().equals("REV" + nextRatingIdNum))) {
            nextRatingIdNum++;
        }
        String ratingId = "REV" + (nextRatingIdNum++);
        String date = LocalDate.now().toString();

        Rating rating = new Rating(ratingId, seller.getId(), reviewer.getId(),
                reviewer.getName(), score, comment, date);

        store.addRating(rating);
        return rating;
    }

    public Rating rateSeller(String sellerId, Student reviewer, double score, String comment, String requestId) {
        Rating rating = rateSeller(sellerId, reviewer, score, comment);
        if (requestId != null && !requestId.trim().isEmpty()) {
            ExchangeRequest req = store.getRequest(requestId.trim());
            if (req != null
                    && req.getSellerId().equalsIgnoreCase(sellerId)
                    && req.getRequesterId().equalsIgnoreCase(reviewer.getId())
                    && req.getStatus() == RequestStatus.COMPLETED
                    && req.getTrackingStep() == ExchangeRequest.STEP_COMPLETED) {
                if (req.advanceTrackingStep()) { // Advances from step 4 to step 5 (Review Submitted)
                    store.updateRequest(req);
                }
            }
        }
        return rating;
    }

    public List<Rating> getReviewsForSeller(String sellerId) {
        return store.getRatingsForSeller(sellerId);
    }

    public List<Rating> getAllReviews() {
        return store.getAllRatings();
    }
}
