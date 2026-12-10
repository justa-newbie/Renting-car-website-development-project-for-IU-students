package com.carrenting.car_renting.service;

import com.carrenting.car_renting.dao.bookingdao;
import com.carrenting.car_renting.dao.cardao;
import com.carrenting.car_renting.dao.reviewdao;
import com.carrenting.car_renting.exception.ResourceNotFoundException;
import com.carrenting.car_renting.model.booking;
import com.carrenting.car_renting.model.review;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class ReviewServiceImpl implements ReviewService {

    private static final int MAX_COMMENT_LENGTH = 1000;
    private static final String COMPLETED = "COMPLETED";

    private final reviewdao reviewDao;
    private final bookingdao bookingDao;
    private final cardao carDao;

    public ReviewServiceImpl(reviewdao reviewDao, bookingdao bookingDao, cardao carDao) {
        this.reviewDao = reviewDao;
        this.bookingDao = bookingDao;
        this.carDao = carDao;
    }

    @Override
    public Page<ReviewView> getReviewsForCar(Integer carId, Pageable pageable) {
        if (!carDao.existsById(carId)) {
            throw new ResourceNotFoundException("Car", "id", carId);
        }
        return reviewDao.findByBooking_Car_CarId(carId, pageable).map(r -> toView(r, carId));
    }

    @Override
    @Transactional
    public ReviewView createReview(Integer carId, Integer renterUserId, Integer bookingId, Integer rating, String comment) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (rating == null || rating < 1 || rating > 5) {
            errors.put("rating", "Rating must be between 1 and 5.");
        }
        String note = (comment == null) ? null : comment.trim();
        if (note != null && note.isEmpty()) {
            note = null;
        }
        if (note != null && note.length() > MAX_COMMENT_LENGTH) {
            errors.put("comment", "Comment must be at most " + MAX_COMMENT_LENGTH + " characters.");
        }
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }

        if (!carDao.existsById(carId)) {
            throw new ResourceNotFoundException("Car", "id", carId);
        }

        booking target = (bookingId != null)
                ? resolveGivenBooking(carId, renterUserId, bookingId)
                : resolveLatestEligibleBooking(carId, renterUserId);

        review entity = new review();
        entity.setBooking(target);
        entity.setRating(rating);
        entity.setComment(note);

        try {
            review saved = reviewDao.saveAndFlush(entity);
            return toView(saved, carId);
        } catch (DataIntegrityViolationException ex) {
            // lost a race against a concurrent review of the same booking (UNIQUE booking_id)
            throw new DuplicateReviewException();
        }
    }

    // ---- helpers ----

    private booking resolveGivenBooking(Integer carId, Integer renterUserId, Integer bookingId) {
        booking found = bookingDao.findById(bookingId).orElse(null);
        // someone else's booking is reported as "not found" so booking ids cannot be probed
        if (found == null || !renterUserId.equals(found.getRenter().getUserId())) {
            throw new ResourceNotFoundException("Booking", "id", bookingId);
        }
        if (!carId.equals(found.getCar().getCarId())) {
            throw new ValidationException(Map.of("bookingId", "This booking is not for this car."));
        }
        if (!COMPLETED.equals(found.getStatus())) {
            throw new NotEligibleException("Only completed bookings can be reviewed.");
        }
        if (reviewDao.existsByBooking_BookingId(found.getBookingId())) {
            throw new DuplicateReviewException();
        }
        return found;
    }

    private booking resolveLatestEligibleBooking(Integer carId, Integer renterUserId) {
        List<booking> completed = bookingDao
                .findByRenter_UserIdAndCar_CarIdAndStatusOrderByEndDatetimeDesc(renterUserId, carId, COMPLETED);
        if (completed.isEmpty()) {
            throw new NotEligibleException("You can only review a car after completing a booking for it.");
        }
        for (booking b : completed) {
            if (!reviewDao.existsByBooking_BookingId(b.getBookingId())) {
                return b;
            }
        }
        throw new DuplicateReviewException();
    }

    private static ReviewView toView(review r, Integer carId) {
        booking b = r.getBooking();
        String reviewer = (b.getRenter() == null) ? null : displayName(b.getRenter().getFullName());
        return new ReviewView(
                r.getReviewId(),
                carId,
                b.getBookingId(),
                reviewer,
                r.getRating(),
                r.getComment(),
                r.getCreatedAt());
    }

    /** "Nguyen Huu Thuy" becomes "Nguyen T."; a single-word name is kept as is. */
    private static String displayName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return null;
        }
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0];
        }
        String last = parts[parts.length - 1];
        return parts[0] + " " + Character.toUpperCase(last.charAt(0)) + ".";
    }
}
