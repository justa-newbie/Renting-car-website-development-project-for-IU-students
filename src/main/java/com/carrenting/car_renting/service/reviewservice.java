package com.carrenting.car_renting.service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface reviewservice {

    /**
     * @throws com.carrenting.car_renting.exception.resourcenotfoundexception if the car does not exist
     */
    Page<ReviewView> getReviewsForCar(Integer carId, Pageable pageable);

    /**
     * Creates a review for a COMPLETED booking of the renter on this car.
     * If bookingId is null, the renter's most recent completed booking of the car that has no review yet is used.
     *
     * @throws ValidationException      invalid rating / comment, or the booking belongs to another car (400)
     * @throws NotEligibleException     no completed booking to review (403)
     * @throws DuplicateReviewException the booking already has a review (409)
     * @throws com.carrenting.car_renting.exception.resourcenotfoundexception car or booking not found (404)
     */
    ReviewView createReview(Integer carId, Integer renterUserId, Integer bookingId, Integer rating, String comment);

    /** Public response shape. reviewerName is abbreviated, e.g. "Nguyen T.". */
    record ReviewView(
            Integer reviewId,
            Integer carId,
            Integer bookingId,
            String reviewerName,
            Integer rating,
            String comment,
            LocalDateTime createdAt) {
    }

    class ValidationException extends RuntimeException {
        private final Map<String, String> fieldErrors;

        public ValidationException(Map<String, String> fieldErrors) {
            super("Validation failed");
            this.fieldErrors = Collections.unmodifiableMap(new LinkedHashMap<>(fieldErrors));
        }

        public Map<String, String> getFieldErrors() {
            return fieldErrors;
        }
    }

    class NotEligibleException extends RuntimeException {
        public NotEligibleException(String message) {
            super(message);
        }
    }

    class DuplicateReviewException extends RuntimeException {
        public DuplicateReviewException() {
            super("This booking has already been reviewed.");
        }
    }
}
