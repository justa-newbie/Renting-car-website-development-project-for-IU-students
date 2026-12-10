package com.carrenting.car_renting.controller;

import com.carrenting.car_renting.exception.ResourceNotFoundException;
import com.carrenting.car_renting.service.BookingService;
import com.carrenting.car_renting.service.DriverService;
import com.carrenting.car_renting.dao.bookingdao;
import com.carrenting.car_renting.dao.cardao;
import com.carrenting.car_renting.dao.discountdao;
import com.carrenting.car_renting.dao.renterdao;
import com.carrenting.car_renting.filter.authfilter;
import com.carrenting.car_renting.model.booking;
import com.carrenting.car_renting.model.car;
import com.carrenting.car_renting.model.discount;
import com.carrenting.car_renting.model.renter;
import com.carrenting.car_renting.util.auditlogger;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api")
public class bookingcontroller {

    private static final Set<String> VALID_PURPOSES = Set.of("TRAVEL", "WEDDING", "BUSINESS", "OTHER");
    private static final Set<String> VALID_PRICING_MODES = Set.of("PER_KM", "PER_DAY", "HYBRID_DAY_AND_KM");
    private static final Set<String> VALID_STATUSES =
            Set.of("PENDING", "CONFIRMED", "ONGOING", "COMPLETED", "CANCELLED");

    // Statuses that occupy the car for the overlap check
    private static final List<String> BLOCKING_STATUSES = List.of("PENDING", "CONFIRMED", "ONGOING");

    private static final Map<String, Set<String>> ALLOWED_TRANSITIONS = Map.of(
            "PENDING", Set.of("CONFIRMED", "CANCELLED"),
            "CONFIRMED", Set.of("ONGOING", "CANCELLED"),
            "ONGOING", Set.of("COMPLETED"),
            "COMPLETED", Set.<String>of(),
            "CANCELLED", Set.<String>of()
    );

    private static final int PURPOSE_NOTE_MAX_LENGTH = 255;
    private static final int MONEY_PRECISION = 12;
    private static final int KM_PRECISION = 10;
    private static final long START_GRACE_MINUTES = 5;
    private static final long MINUTES_PER_DAY = 1440;
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    // Business code is derived, not stored: "IU" + (1000 + booking_id)
    private static final Pattern BOOKING_CODE = Pattern.compile("[Ii][Uu]([1-9]\\d{3,8})");
    private static final int CODE_OFFSET = 1000;

    private final bookingdao bookingDao;
    private final renterdao renterDao;
    private final cardao carDao;
    private final discountdao discountDao;
    private final auditlogger auditLogger;
    private final BookingService bookingService;

    public bookingcontroller(
            bookingdao bookingDao,
            renterdao renterDao,
            cardao carDao,
            discountdao discountDao,
            auditlogger auditLogger,
            BookingService bookingService) {
        this.bookingDao = bookingDao;
        this.renterDao = renterDao;
        this.carDao = carDao;
        this.discountDao = discountDao;
        this.auditLogger = auditLogger;
        this.bookingService = bookingService;
    }

    // ---------------------------------------------------------------- reads

    @GetMapping("/bookings")
    public ResponseEntity<List<booking>> getAllBookings(HttpServletRequest request) {
        if (!isAdmin(request)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(bookingDao.findAllByOrderByCreatedAtDesc());
    }

    @GetMapping("/bookings/{id:\\d+}")
    public ResponseEntity<booking> getBookingById(@PathVariable Integer id, HttpServletRequest request) {
        booking found = bookingDao.findById(id).orElse(null);
        if (found == null) {
            return ResponseEntity.notFound().build();
        }
        if (!canAccess(request, found)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(found);
    }

    @GetMapping("/bookings/me")
    public ResponseEntity<?> getMyBookings(HttpServletRequest request) {
        Integer userId = sessionUserId(request);
        if (userId == null) {
            return loginRequired();
        }
        return ResponseEntity.ok(bookingDao.findByRenter_UserIdOrderByCreatedAtDesc(userId));
    }

    @GetMapping("/bookings/{code:[Ii][Uu]\\d+}")
    public ResponseEntity<?> getBookingByCode(@PathVariable String code, HttpServletRequest request) {
        if (sessionUserId(request) == null) {
            return loginRequired();
        }
        Matcher matcher = BOOKING_CODE.matcher(code);
        booking found = matcher.matches()
                ? bookingDao.findById(Integer.parseInt(matcher.group(1)) - CODE_OFFSET).orElse(null)
                : null;
        // Codes are sequential, so someone else's booking looks the same as a missing one
        if (found == null || !canAccess(request, found)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("message", "Booking not found."));
        }
        return ResponseEntity.ok(found);
    }

    @GetMapping("/bookings/renter/{userId}")
    public ResponseEntity<List<booking>> getBookingsByRenterId(
            @PathVariable Integer userId,
            HttpServletRequest request) {
        if (!isAdmin(request) && !userId.equals(sessionUserId(request))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(bookingDao.findByRenter_UserIdOrderByCreatedAtDesc(userId));
    }

    @GetMapping("/bookings/car/{carId}")
    public ResponseEntity<List<booking>> getBookingsByCarId(
            @PathVariable Integer carId,
            HttpServletRequest request) {
        if (!isAdmin(request)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(bookingDao.findByCar_CarId(carId));
    }

    @GetMapping("/bookings/status/{status}")
    public ResponseEntity<List<booking>> getBookingsByStatus(
            @PathVariable String status,
            HttpServletRequest request) {
        if (!isAdmin(request)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        String normalizedStatus = normalize(status);
        if (normalizedStatus == null || !VALID_STATUSES.contains(normalizedStatus)) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(bookingDao.findByStatusOrderByCreatedAtDesc(normalizedStatus));
    }

    // ------------------------------------------------------------- creation

    @PostMapping("/bookings")
    public ResponseEntity<booking> createBooking(
            @RequestBody booking req,
            HttpServletRequest request) {
        if (req == null) {
            return ResponseEntity.badRequest().build();
        }

        Integer sessionId = sessionUserId(request);
        Integer renterId = (req.getRenter() != null) ? req.getRenter().getUserId() : null;
        if (renterId == null) {
            renterId = sessionId;
        }
        Integer carId = (req.getCar() != null) ? req.getCar().getCarId() : null;
        if (renterId == null || carId == null) {
            return ResponseEntity.badRequest().build();
        }
        if (!isAdmin(request) && !renterId.equals(sessionId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        // ---- field validation (no DB access yet) ----
        String purpose = normalize(req.getPurpose());
        String mode = normalize(req.getPricingMode());
        if (purpose == null || !VALID_PURPOSES.contains(purpose)
                || mode == null || !VALID_PRICING_MODES.contains(mode)) {
            return ResponseEntity.badRequest().build();
        }
        if (!req.isTermsAccepted()) {
            return ResponseEntity.badRequest().build();
        }

        String note = isBlank(req.getPurposeNote()) ? null : req.getPurposeNote().trim();
        if (note != null && note.length() > PURPOSE_NOTE_MAX_LENGTH) {
            return ResponseEntity.badRequest().build();
        }

        LocalDateTime start = req.getStartDatetime();
        LocalDateTime end = req.getEndDatetime();
        LocalDateTime now = LocalDateTime.now();
        if (start == null || end == null
                || !end.isAfter(start)
                || start.isBefore(now.minusMinutes(START_GRACE_MINUTES))) {
            return ResponseEntity.badRequest().build();
        }

        BigDecimal estimatedKm = req.getEstimatedKm();
        if (estimatedKm != null) {
            estimatedKm = estimatedKm.setScale(2, RoundingMode.HALF_UP);
            if (estimatedKm.signum() < 0 || estimatedKm.precision() > KM_PRECISION) {
                return ResponseEntity.badRequest().build();
            }
        }
        if (usesKm(mode) && (estimatedKm == null || estimatedKm.signum() <= 0)) {
            return ResponseEntity.badRequest().build();
        }

        String discountCode = null;
        if (req.getDiscount() != null) {
            if (isBlank(req.getDiscount().getCode())) {
                return ResponseEntity.badRequest().build();
            }
            discountCode = normalize(req.getDiscount().getCode());
        }

        // ---- entity lookups and business rules ----
        renter foundRenter = renterDao.findById(renterId).orElse(null);
        if (foundRenter == null) {
            return ResponseEntity.notFound().build();
        }
        car foundCar = carDao.findById(carId).orElse(null);
        if (foundCar == null) {
            return ResponseEntity.notFound().build();
        }
        if (!foundRenter.isActive() || !foundRenter.hasApprovedLicense()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        if (!"AVAILABLE".equals(foundCar.getStatus())) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }

        discount foundDiscount = null;
        if (discountCode != null) {
            foundDiscount = discountDao.findByCode(discountCode).orElse(null);
            if (foundDiscount == null || !isDiscountUsable(foundDiscount, now)) {
                return ResponseEntity.badRequest().build();
            }
        }

        if (bookingDao.existsByCar_CarIdAndStatusInAndStartDatetimeLessThanAndEndDatetimeGreaterThan(
                carId, BLOCKING_STATUSES, end, start)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }

        // ---- server-side pricing (client-supplied prices are ignored) ----
        BigDecimal basePrice = computeBase(mode, foundCar, daysBetween(start, end), estimatedKm);
        if (basePrice.precision() > MONEY_PRECISION) {
            return ResponseEntity.badRequest().build();
        }
        BigDecimal discountAmount = (foundDiscount == null)
                ? BigDecimal.ZERO.setScale(2)
                : computeDiscount(foundDiscount, basePrice);
        BigDecimal totalPrice = basePrice.subtract(discountAmount);

        // Whitelist copy: never trust id, status, prices, actualKm or timestamps from the body
        booking toSave = new booking();
        toSave.setRenter(foundRenter);
        toSave.setCar(foundCar);
        toSave.setDiscount(foundDiscount);
        toSave.setPurpose(purpose);
        toSave.setPurposeNote(note);
        toSave.setPricingMode(mode);
        toSave.setStartDatetime(start);
        toSave.setEndDatetime(end);
        toSave.setEstimatedKm(estimatedKm);
        toSave.setActualKm(null);
        toSave.setBasePrice(basePrice);
        toSave.setDiscountAmount(discountAmount);
        toSave.setTotalPrice(totalPrice);
        toSave.setTermsAccepted(true);
        toSave.setStatus("PENDING");

        try {
            booking saved = bookingDao.saveAndFlush(toSave);
            auditIfAdmin(request, "CREATE_BOOKING", saved.getBookingId(),
                    "Created booking renterId=" + renterId + " carId=" + carId
                            + " total=" + saved.getTotalPrice());
            return ResponseEntity.status(HttpStatus.CREATED).body(saved);
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
    }

    // ---------------------------------------------------- state transitions

    @PatchMapping("/bookings/{id}/status")
    public ResponseEntity<booking> updateBookingStatus(
            @PathVariable Integer id,
            @RequestParam String status,
            @RequestParam(required = false) BigDecimal actualKm,
            HttpServletRequest request) {
        if (!isAdmin(request)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        String target = normalize(status);
        if (target == null || !VALID_STATUSES.contains(target)) {
            return ResponseEntity.badRequest().build();
        }
        booking existing = bookingDao.findById(id).orElse(null);
        if (existing == null) {
            return ResponseEntity.notFound().build();
        }
        return applyTransition(existing, target, actualKm, "SET_BOOKING_STATUS", request);
    }

    @PostMapping("/bookings/{id}/cancel")
    public ResponseEntity<booking> cancelBooking(@PathVariable Integer id, HttpServletRequest request) {
        booking existing = bookingDao.findById(id).orElse(null);
        if (existing == null) {
            return ResponseEntity.notFound().build();
        }
        if (!canAccess(request, existing)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return applyTransition(existing, "CANCELLED", null, "CANCEL_BOOKING", request);
    }

    @PostMapping("/bookings/{id}/complete")
    public ResponseEntity<booking> completeBooking(
            @PathVariable Integer id,
            @RequestParam(required = false) BigDecimal actualKm,
            HttpServletRequest request) {
        if (!isAdmin(request)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        booking existing = bookingDao.findById(id).orElse(null);
        if (existing == null) {
            return ResponseEntity.notFound().build();
        }
        return applyTransition(existing, "COMPLETED", actualKm, "COMPLETE_BOOKING", request);
    }

    @DeleteMapping("/bookings/{id}")
    public ResponseEntity<Void> deleteBooking(@PathVariable Integer id, HttpServletRequest request) {
        if (!isAdmin(request)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        booking existing = bookingDao.findById(id).orElse(null);
        if (existing == null) {
            return ResponseEntity.notFound().build();
        }
        if ("ONGOING".equals(existing.getStatus())) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
        try {
            bookingDao.deleteById(id);
            bookingDao.flush();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
        auditIfAdmin(request, "DELETE_BOOKING", id, "Deleted booking");
        return ResponseEntity.noContent().build();
    }

    // --------------------------------------------------- driver assignment

    /** Body: {"driverId": 5} assigns or replaces, {"driverId": null} unassigns. */
    @PatchMapping("/admin/bookings/{id}/driver")
    public ResponseEntity<?> assignDriver(
            @PathVariable Integer id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        if (!isAdmin(request)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        Object raw = body.get("driverId");
        if (!body.containsKey("driverId") || (raw != null && !(raw instanceof Integer))) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "driverId is required: an integer, or null to unassign."));
        }
        try {
            booking saved = bookingService.assignDriver(id, (Integer) raw);
            auditIfAdmin(request, "ASSIGN_DRIVER", id, "driverId=" + raw);
            return ResponseEntity.ok(saved);
        } catch (ResourceNotFoundException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", ex.getMessage()));
        } catch (DriverService.DriverConflictException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", ex.getMessage()));
        }
    }

    // -------------------------------------------------------------- helpers

    private ResponseEntity<booking> applyTransition(
            booking b,
            String target,
            BigDecimal actualKm,
            String action,
            HttpServletRequest request) {
        Set<String> allowed = ALLOWED_TRANSITIONS.get(b.getStatus());
        if (allowed == null || !allowed.contains(target)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
        if ("COMPLETED".equals(target) && !applyActualKm(b, actualKm)) {
            return ResponseEntity.badRequest().build();
        }

        String previous = b.getStatus();
        b.setStatus(target);
        booking saved = bookingDao.save(b);
        auditIfAdmin(request, action, saved.getBookingId(),
                "Status " + previous + " -> " + target + " total=" + saved.getTotalPrice());
        return ResponseEntity.ok(saved);
    }

    /**
     * Records actual km on completion and re-prices km-based modes.
     * Returns false if actual km is missing for a km-based mode, negative or too large.
     */
    private boolean applyActualKm(booking b, BigDecimal actualKm) {
        boolean kmBased = usesKm(b.getPricingMode());
        if (actualKm == null) {
            return !kmBased;
        }
        BigDecimal km = actualKm.setScale(2, RoundingMode.HALF_UP);
        if (km.signum() < 0 || km.precision() > KM_PRECISION) {
            return false;
        }
        b.setActualKm(km);

        if (kmBased) {
            BigDecimal basePrice = computeBase(
                    b.getPricingMode(), b.getCar(), daysBetween(b.getStartDatetime(), b.getEndDatetime()), km);
            if (basePrice.precision() > MONEY_PRECISION) {
                return false;
            }
            BigDecimal discountAmount = (b.getDiscount() == null)
                    ? BigDecimal.ZERO.setScale(2)
                    : computeDiscount(b.getDiscount(), basePrice);
            b.setBasePrice(basePrice);
            b.setDiscountAmount(discountAmount);
            b.setTotalPrice(basePrice.subtract(discountAmount));
        }
        return true;
    }

    private static boolean usesKm(String mode) {
        return "PER_KM".equals(mode) || "HYBRID_DAY_AND_KM".equals(mode);
    }

    /** Billed in started 24h blocks, minimum 1 day. */
    private static long daysBetween(LocalDateTime start, LocalDateTime end) {
        long minutes = Duration.between(start, end).toMinutes();
        return Math.max(1L, (minutes + MINUTES_PER_DAY - 1) / MINUTES_PER_DAY);
    }

    private static BigDecimal computeBase(String mode, car c, long days, BigDecimal km) {
        BigDecimal dayPart = c.getPricePerDay().multiply(BigDecimal.valueOf(days));
        BigDecimal kmPart = (km == null) ? BigDecimal.ZERO : c.getPricePerKm().multiply(km);
        BigDecimal base;
        switch (mode) {
            case "PER_DAY":
                base = dayPart;
                break;
            case "PER_KM":
                base = kmPart;
                break;
            default:
                base = dayPart.add(kmPart);
                break;
        }
        return base.setScale(2, RoundingMode.HALF_UP);
    }

    /** Discount amount, rounded to 2 decimals and capped at the base price. */
    private static BigDecimal computeDiscount(discount d, BigDecimal basePrice) {
        BigDecimal amount;
        if ("PERCENTAGE".equals(d.getDiscountType())) {
            amount = basePrice.multiply(d.getDiscountValue()).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        } else {
            amount = d.getDiscountValue().setScale(2, RoundingMode.HALF_UP);
        }
        if (amount.compareTo(basePrice) > 0) {
            amount = basePrice;
        }
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private static boolean isDiscountUsable(discount d, LocalDateTime now) {
        return d.isActive()
                && d.getValidFrom() != null && d.getValidTo() != null
                && !now.isBefore(d.getValidFrom())
                && !now.isAfter(d.getValidTo());
    }

    private void auditIfAdmin(HttpServletRequest request, String action, Integer bookingId, String details) {
        if (isAdmin(request)) {
            auditLogger.logCurrentAdmin(action, "BOOKING", String.valueOf(bookingId), details);
        }
    }

    private static ResponseEntity<?> loginRequired() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", "Login required."));
    }

    private static Integer sessionUserId(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object id = session.getAttribute(authfilter.SESSION_USER_ID);
        return (id instanceof Integer) ? (Integer) id : null;
    }

    private static boolean isAdmin(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session != null && "ADMIN".equals(session.getAttribute(authfilter.SESSION_USER_ROLE));
    }

    private static boolean canAccess(HttpServletRequest request, booking b) {
        if (isAdmin(request)) {
            return true;
        }
        Integer sessionId = sessionUserId(request);
        return sessionId != null
                && b.getRenter() != null
                && sessionId.equals(b.getRenter().getUserId());
    }

    private static String normalize(String value) {
        return value == null ? null : value.trim().toUpperCase();
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
