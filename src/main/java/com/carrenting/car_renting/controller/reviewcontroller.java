package com.carrenting.car_renting.controller;

import com.carrenting.car_renting.exception.ResourceNotFoundException;
import com.carrenting.car_renting.filter.authfilter;
import com.carrenting.car_renting.service.ReviewService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/cars/{id}/reviews")
public class reviewcontroller {

    private static final int MAX_PAGE_SIZE = 100;

    private final ReviewService reviewService;

    public reviewcontroller(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    public record createreviewrequest(
            Integer bookingId,

            @NotNull(message = "Rating is required.")
            @Min(value = 1, message = "Rating must be between 1 and 5.")
            @Max(value = 5, message = "Rating must be between 1 and 5.")
            Integer rating,

            @Size(max = 1000, message = "Comment must be at most 1000 characters.")
            String comment) {
    }

    /** Newest first. The body is a plain array; the total number of reviews is in the X-Total-Count header. */
    @GetMapping
    public ResponseEntity<List<ReviewService.ReviewView>> getReviews(
            @PathVariable Integer id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            return ResponseEntity.badRequest().build();
        }
        try {
            Page<ReviewService.ReviewView> result = reviewService.getReviewsForCar(
                    id,
                    PageRequest.of(page, size, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("reviewId"))));
            return ResponseEntity.ok()
                    .header("X-Total-Count", String.valueOf(result.getTotalElements()))
                    .body(result.getContent());
        } catch (ResourceNotFoundException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping
    public ResponseEntity<?> createReview(
            @PathVariable Integer id,
            @Valid @RequestBody createreviewrequest body,
            BindingResult bindingResult,
            HttpServletRequest request) {
        Integer userId = sessionUserId(request);
        if (userId == null) {
            return error(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Please login first.", null);
        }
        if (bindingResult.hasErrors()) {
            return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Validation failed.",
                    toFieldErrors(bindingResult));
        }
        try {
            ReviewService.ReviewView created = reviewService.createReview(
                    id, userId, body.bookingId(), body.rating(), body.comment());
            return ResponseEntity.status(HttpStatus.CREATED).body(created);
        } catch (ReviewService.ValidationException ex) {
            return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Validation failed.", ex.getFieldErrors());
        } catch (ReviewService.NotEligibleException ex) {
            return error(HttpStatus.FORBIDDEN, "REVIEW_NOT_ALLOWED", ex.getMessage(), null);
        } catch (ReviewService.DuplicateReviewException ex) {
            return error(HttpStatus.CONFLICT, "REVIEW_ALREADY_EXISTS", ex.getMessage(), null);
        } catch (ResourceNotFoundException ex) {
            return error(HttpStatus.NOT_FOUND, "NOT_FOUND", "Car or booking not found.", null);
        }
    }

    // ---- helpers ----

    private static Integer sessionUserId(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object userId = session.getAttribute(authfilter.SESSION_USER_ID);
        return (userId instanceof Integer) ? (Integer) userId : null;
    }

    /** {status, code, message, timestamp, fieldErrors} plus the legacy "error" key used by the filters and login. */
    private static ResponseEntity<Map<String, Object>> error(
            HttpStatus status, String code, String message, Map<String, String> fieldErrors) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", status.value());
        body.put("code", code);
        body.put("message", message);
        body.put("error", message);
        body.put("timestamp", LocalDateTime.now().toString());
        body.put("fieldErrors", fieldErrors == null ? Map.of() : fieldErrors);
        return ResponseEntity.status(status).body(body);
    }

    private static Map<String, String> toFieldErrors(BindingResult result) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fieldError : result.getFieldErrors()) {
            errors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }
        return errors;
    }
}
