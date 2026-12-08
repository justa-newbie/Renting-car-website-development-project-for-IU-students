package com.carrenting.car_renting.controller;

import com.carrenting.car_renting.dao.BookingDao;
import com.carrenting.car_renting.filter.authfilter;
import com.carrenting.car_renting.model.Booking;
import com.carrenting.car_renting.model.driverlicense;
import com.carrenting.car_renting.model.renter;
import com.carrenting.car_renting.service.BookingService;
import com.carrenting.car_renting.util.auditlogger;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private static final Set<String> ALLOWED_PAYMENT_STATUSES = Set.of("UNPAID", "PAID", "REFUNDED");

    private final BookingService bookingService;
    private final BookingDao bookingDao;
    private final auditlogger auditLogger;

    public BookingController(BookingService bookingService, BookingDao bookingDao, auditlogger auditLogger) {
        this.bookingService = bookingService;
        this.bookingDao = bookingDao;
        this.auditLogger = auditLogger;
    }

    @GetMapping
    public List<BookingResponse> getAllBookings(@RequestParam(required = false) String status) {
        List<Booking> bookings = (status != null && !status.isBlank())
                ? bookingService.getBookingsByStatus(status.trim().toUpperCase(), Pageable.unpaged()).getContent()
                : bookingService.getAllBookings(Pageable.unpaged()).getContent();
        return bookings.stream().map(BookingResponse::from).toList();
    }

    @GetMapping("/me")
    public ResponseEntity<?> getMyBookings(HttpServletRequest request) {
        Integer userId = sessionUserId(request);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Unauthorized"));
        }
        List<BookingResponse> list = bookingService.getBookingsByRenter(userId, Pageable.unpaged())
                .getContent()
                .stream()
                .map(BookingResponse::from)
                .toList();
        return ResponseEntity.ok(list);
    }

    @GetMapping("/{codeOrId}")
    public ResponseEntity<?> getBooking(@PathVariable String codeOrId, HttpServletRequest request) {
        Integer userId = sessionUserId(request);
        boolean admin = isAdmin(request);

        Booking booking = codeOrId.matches("\\d+")
                ? bookingService.getBookingById(Integer.valueOf(codeOrId))
                : bookingService.getBookingByCode(codeOrId);

        if (!admin && (userId == null || !booking.getRenter().getUserId().equals(userId))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Forbidden"));
        }
        return ResponseEntity.ok(BookingResponse.from(booking));
    }

    @PostMapping
    public ResponseEntity<?> createBooking(@RequestBody BookingRequest req, HttpServletRequest request) {
        Integer userId = sessionUserId(request);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Unauthorized"));
        }
        if (req.carId == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "carId is required."));
        }

        Booking bookingReq = new Booking();
        bookingReq.setStartDate(req.from != null ? req.from : req.startDate);
        bookingReq.setEndDate(req.to != null ? req.to : req.endDate);
        bookingReq.setWithDriver(req.withDriver);
        bookingReq.setPickupLocation(req.pickup != null ? req.pickup : req.pickupLocation);
        String payMethod = req.payment != null ? req.payment : req.paymentMethod;
        if (payMethod != null && !payMethod.isBlank()) {
            bookingReq.setPaymentMethod(payMethod.trim().toUpperCase());
        }
        bookingReq.setNote(req.note);
        if (req.extras != null && !req.extras.isEmpty()) {
            bookingReq.setExtras(String.join(",", req.extras));
        }
        if (req.contact != null) {
            bookingReq.setContactName(req.contact.name);
            bookingReq.setContactPhone(req.contact.phone);
            bookingReq.setContactEmail(req.contact.email);
            bookingReq.setContactLicense(req.contact.license);
        }

        String discountCode = req.couponCode != null ? req.couponCode : req.discountCode;
        Booking created = bookingService.createBooking(userId, req.carId, bookingReq, discountCode);

        if (req.paymentStatus != null && "PAID".equalsIgnoreCase(req.paymentStatus.trim())) {
            created.setPaymentStatus("PAID");
            created = bookingDao.save(created);
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(BookingResponse.from(created));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<?> updateStatus(
            @PathVariable Integer id,
            @RequestBody(required = false) Map<String, String> body,
            @RequestParam(required = false) String status) {
        String rawStatus = status != null ? status : (body != null ? body.get("status") : null);
        if (rawStatus == null || rawStatus.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "status is required."));
        }
        String normalized = rawStatus.trim().toUpperCase();
        String rawPayStatus = body != null ? body.get("paymentStatus") : null;
        String normalizedPayStatus = null;
        if (rawPayStatus != null && !rawPayStatus.isBlank()) {
            normalizedPayStatus = rawPayStatus.trim().toUpperCase();
            if (!ALLOWED_PAYMENT_STATUSES.contains(normalizedPayStatus)) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid paymentStatus: " + rawPayStatus));
            }
        }

        Booking updated = bookingService.updateBookingStatus(id, normalized);

        if (normalizedPayStatus != null) {
            updated.setPaymentStatus(normalizedPayStatus);
            updated = bookingDao.save(updated);
        } else if ("COMPLETED".equals(normalized) && !"PAID".equalsIgnoreCase(updated.getPaymentStatus())) {
            updated.setPaymentStatus("PAID");
            updated = bookingDao.save(updated);
        } else if ("CANCELLED".equals(normalized) && "PAID".equalsIgnoreCase(updated.getPaymentStatus())) {
            updated.setPaymentStatus("REFUNDED");
            updated = bookingDao.save(updated);
        }

        auditLogger.logCurrentAdmin("UPDATE_BOOKING_STATUS", "BOOKING", String.valueOf(id),
                "Set status=" + normalized);
        return ResponseEntity.ok(BookingResponse.from(updated));
    }

    @RequestMapping(value = "/{id}/cancel", method = {RequestMethod.POST, RequestMethod.PATCH})
    public ResponseEntity<?> cancelBooking(@PathVariable Integer id, HttpServletRequest request) {
        Integer userId = sessionUserId(request);
        boolean admin = isAdmin(request);
        Booking existing = bookingService.getBookingById(id);

        if (!admin && (userId == null || !existing.getRenter().getUserId().equals(userId))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Forbidden"));
        }

        Booking cancelled = bookingService.cancelBooking(id);
        return ResponseEntity.ok(BookingResponse.from(cancelled));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteBooking(@PathVariable Integer id) {
        bookingService.deleteBooking(id);
        auditLogger.logCurrentAdmin("DELETE_BOOKING", "BOOKING", String.valueOf(id), "Deleted booking");
        return ResponseEntity.noContent().build();
    }

    private Integer sessionUserId(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session != null ? (Integer) session.getAttribute(authfilter.SESSION_USER_ID) : null;
    }

    private boolean isAdmin(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session != null && "ADMIN".equals(session.getAttribute(authfilter.SESSION_USER_ROLE));
    }

    public static class BookingRequest {
        public Integer carId;
        public LocalDate from;
        public LocalDate to;
        public LocalDate startDate;
        public LocalDate endDate;
        public boolean withDriver;
        public String pickup;
        public String pickupLocation;
        public String couponCode;
        public String discountCode;
        public String payment;
        public String paymentMethod;
        public String paymentStatus;
        public String note;
        public List<String> extras;
        public ContactInfo contact;
    }

    public static class BookingResponse {
        public Integer id;
        public String code;
        public Integer carId;
        public Integer userId;
        public String from;
        public String to;
        public boolean withDriver;
        public String pickup;
        public String couponCode;
        public String payment;
        public String paymentStatus;
        public String status;
        public String note;
        public List<String> extras;
        public long days;
        public BigDecimal subtotal;
        public BigDecimal discount;
        public BigDecimal total;
        public BigDecimal deposit;
        public String createdAt;
        public ContactInfo contact;

        public static BookingResponse from(Booking b) {
            BookingResponse r = new BookingResponse();
            r.id = b.getBookingId();
            r.code = b.getBookingCode();
            r.carId = b.getCar() != null ? b.getCar().getCarId() : null;
            r.userId = b.getRenter() != null ? b.getRenter().getUserId() : null;
            r.from = b.getStartDate() != null ? b.getStartDate().toString() : null;
            r.to = b.getEndDate() != null ? b.getEndDate().toString() : null;
            r.withDriver = b.isWithDriver();
            r.pickup = b.getPickupLocation() != null ? b.getPickupLocation() : "";
            r.couponCode = b.getDiscount() != null ? b.getDiscount().getCode() : "";
            r.payment = b.getPaymentMethod() != null ? b.getPaymentMethod().toLowerCase() : "cash";
            r.paymentStatus = b.getPaymentStatus() != null ? b.getPaymentStatus().toLowerCase() : "unpaid";
            r.status = b.getStatus() != null ? b.getStatus().toLowerCase() : "pending";
            r.note = b.getNote() != null ? b.getNote() : "";
            r.extras = (b.getExtras() != null && !b.getExtras().isBlank())
                    ? Arrays.stream(b.getExtras().split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList()
                    : List.of();
            if (b.getStartDate() != null && b.getEndDate() != null) {
                r.days = Math.max(1, ChronoUnit.DAYS.between(b.getStartDate(), b.getEndDate()));
            } else {
                r.days = 1;
            }
            r.subtotal = b.getTotalPrice();
            r.discount = b.getDiscountAmount() != null ? b.getDiscountAmount() : BigDecimal.ZERO;
            r.total = b.getFinalPrice();
            r.deposit = (b.isWithDriver() || b.getCar() == null || b.getCar().isDriverOnly())
                    ? BigDecimal.ZERO
                    : (b.getCar().getDeposit() != null ? b.getCar().getDeposit() : BigDecimal.ZERO);
            r.createdAt = b.getCreatedAt() != null ? b.getCreatedAt().toLocalDate().toString() : LocalDate.now().toString();

            renter ren = b.getRenter();
            ContactInfo c = new ContactInfo();
            String renterName = ren != null ? ren.getFullName() : "";
            String renterPhone = ren != null ? ren.getPhoneNumber() : "";
            String renterEmail = ren != null ? ren.getEmail() : "";
            driverlicense dl = ren != null ? ren.getDriverLicense() : null;
            String renterLicense = dl != null && dl.getLicenseNumber() != null ? dl.getLicenseNumber() : "";

            c.name = (b.getContactName() != null && !b.getContactName().isBlank()) ? b.getContactName() : renterName;
            c.phone = (b.getContactPhone() != null && !b.getContactPhone().isBlank()) ? b.getContactPhone() : renterPhone;
            c.email = (b.getContactEmail() != null && !b.getContactEmail().isBlank()) ? b.getContactEmail() : renterEmail;
            c.license = (b.getContactLicense() != null && !b.getContactLicense().isBlank()) ? b.getContactLicense() : renterLicense;
            r.contact = c;
            return r;
        }
    }

    public static class ContactInfo {
        public String name = "";
        public String phone = "";
        public String email = "";
        public String license = "";
    }
}
