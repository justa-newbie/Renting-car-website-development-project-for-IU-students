package com.carrenting.car_renting.controller;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.carrenting.car_renting.dao.bookingdao;
import com.carrenting.car_renting.exception.resourcenotfoundexception;
import com.carrenting.car_renting.filter.authfilter;
import com.carrenting.car_renting.model.booking;
import com.carrenting.car_renting.model.driverlicense;
import com.carrenting.car_renting.model.renter;
import com.carrenting.car_renting.service.bookingservice;
import com.carrenting.car_renting.service.driverservice;
import com.carrenting.car_renting.util.auditlogger;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@RestController
@RequestMapping("/api/bookings")
public class bookingcontroller {

    private static final Set<String> ALLOWED_PAYMENT_STATUSES = Set.of("UNPAID", "PAID", "REFUNDED");
    private static final Set<String> VALID_STATUSES =
            Set.of("PENDING", "CONFIRMED", "ONGOING", "COMPLETED", "CANCELLED");

    private final bookingservice bookingService;
    private final bookingdao bookingDao;
    private final auditlogger auditLogger;

    public bookingcontroller(bookingservice bookingService, bookingdao bookingDao, auditlogger auditLogger) {
        this.bookingService = bookingService;
        this.bookingDao = bookingDao;
        this.auditLogger = auditLogger;
    }

    @GetMapping
    public List<bookingresponse> getAllBookings(@RequestParam(required = false) String status) {
        List<booking> bookings = (status != null && !status.isBlank())
                ? bookingService.getBookingsByStatus(status.trim().toUpperCase(), Pageable.unpaged()).getContent()
                : bookingService.getAllBookings(Pageable.unpaged()).getContent();
        return bookings.stream().map(bookingresponse::from).toList();
    }

    @GetMapping("/me")
    public ResponseEntity<?> getMyBookings(HttpServletRequest request) {
        Integer userId = sessionUserId(request);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Unauthorized"));
        }
        List<bookingresponse> list = bookingService.getBookingsByRenter(userId, Pageable.unpaged())
                .getContent()
                .stream()
                .map(bookingresponse::from)
                .toList();
        return ResponseEntity.ok(list);
    }

    @GetMapping("/renter/{userId}")
    public ResponseEntity<?> getBookingsByRenterId(
            @PathVariable Integer userId,
            HttpServletRequest request) {
        if (!isAdmin(request) && !userId.equals(sessionUserId(request))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Forbidden"));
        }
        List<bookingresponse> list = bookingService.getBookingsByRenter(userId, Pageable.unpaged())
                .getContent()
                .stream()
                .map(bookingresponse::from)
                .toList();
        return ResponseEntity.ok(list);
    }

    @GetMapping("/car/{carId}")
    public ResponseEntity<?> getBookingsByCarId(
            @PathVariable Integer carId,
            HttpServletRequest request) {
        if (!isAdmin(request)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Forbidden"));
        }
        List<bookingresponse> list = bookingDao.findByCar_CarId(carId)
                .stream()
                .map(bookingresponse::from)
                .toList();
        return ResponseEntity.ok(list);
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<?> getBookingsByStatus(
            @PathVariable String status,
            HttpServletRequest request) {
        if (!isAdmin(request)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Forbidden"));
        }
        String normalizedStatus = status == null ? null : status.trim().toUpperCase();
        if (normalizedStatus == null || !VALID_STATUSES.contains(normalizedStatus)) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid status: " + status));
        }
        List<bookingresponse> list = bookingService.getBookingsByStatus(normalizedStatus, Pageable.unpaged())
                .getContent()
                .stream()
                .map(bookingresponse::from)
                .toList();
        return ResponseEntity.ok(list);
    }

    @GetMapping("/{codeOrId}")
    public ResponseEntity<?> getBooking(@PathVariable String codeOrId, HttpServletRequest request) {
        Integer userId = sessionUserId(request);
        boolean admin = isAdmin(request);

        booking booking = codeOrId.matches("\\d+")
                ? bookingService.getBookingById(Integer.valueOf(codeOrId))
                : bookingService.getBookingByCode(codeOrId);

        if (!admin && (userId == null || !booking.getRenter().getUserId().equals(userId))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Forbidden"));
        }
        return ResponseEntity.ok(bookingresponse.from(booking));
    }

    @PostMapping
    public ResponseEntity<?> createBooking(@RequestBody bookingrequest req, HttpServletRequest request) {
        Integer userId = sessionUserId(request);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Unauthorized"));
        }
        if (req.carId == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "carId is required."));
        }

        booking bookingReq = new booking();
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
        booking created = bookingService.createBooking(userId, req.carId, bookingReq, discountCode);

        if (req.paymentStatus != null && "PAID".equalsIgnoreCase(req.paymentStatus.trim())) {
            created.setPaymentStatus("PAID");
            created = bookingDao.save(created);
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(bookingresponse.from(created));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<?> updateStatus(
            @PathVariable Integer id,
            @RequestBody(required = false) Map<String, Object> body,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) BigDecimal actualKm,
            HttpServletRequest request) {
        Object rawBodyStatus = body != null ? body.get("status") : null;
        String rawStatus = status != null ? status : (rawBodyStatus != null ? String.valueOf(rawBodyStatus) : null);
        if (rawStatus == null || rawStatus.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "status is required."));
        }
        String normalized = rawStatus.trim().toUpperCase();

        Object rawBodyPay = body != null ? body.get("paymentStatus") : null;
        String rawPayStatus = rawBodyPay != null ? String.valueOf(rawBodyPay) : null;
        String normalizedPayStatus = null;
        if (rawPayStatus != null && !rawPayStatus.isBlank()) {
            normalizedPayStatus = rawPayStatus.trim().toUpperCase();
            if (!ALLOWED_PAYMENT_STATUSES.contains(normalizedPayStatus)) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid paymentStatus: " + rawPayStatus));
            }
        }

        BigDecimal resolvedKm = actualKm;
        if (resolvedKm == null && body != null && body.get("actualKm") != null) {
            try {
                resolvedKm = new BigDecimal(String.valueOf(body.get("actualKm")));
            } catch (NumberFormatException ex) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid actualKm value."));
            }
        }

        booking updated = bookingService.updateBookingStatus(id, normalized);
        if (resolvedKm != null) {
            updated.setActualKm(resolvedKm);
            updated = bookingDao.save(updated);
        }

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

        auditIfAdmin(request, "UPDATE_BOOKING_STATUS", id, "Set status=" + normalized);
        return ResponseEntity.ok(bookingresponse.from(updated));
    }

    @PostMapping("/{id}/complete")
    public ResponseEntity<?> completeBooking(
            @PathVariable Integer id,
            @RequestParam(required = false) BigDecimal actualKm,
            HttpServletRequest request) {
        if (!isAdmin(request)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Forbidden"));
        }
        booking updated = bookingService.updateBookingStatus(id, "COMPLETED");
        if (actualKm != null) {
            updated.setActualKm(actualKm);
        }
        if (!"PAID".equalsIgnoreCase(updated.getPaymentStatus())) {
            updated.setPaymentStatus("PAID");
        }
        updated = bookingDao.save(updated);
        auditIfAdmin(request, "COMPLETE_BOOKING", id, "Completed booking");
        return ResponseEntity.ok(bookingresponse.from(updated));
    }

    @RequestMapping(value = "/{id}/cancel", method = {RequestMethod.POST, RequestMethod.PATCH})
    public ResponseEntity<?> cancelBooking(@PathVariable Integer id, HttpServletRequest request) {
        Integer userId = sessionUserId(request);
        boolean admin = isAdmin(request);
        booking existing = bookingService.getBookingById(id);

        if (!admin && (userId == null || !existing.getRenter().getUserId().equals(userId))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Forbidden"));
        }

        booking cancelled = bookingService.cancelBooking(id);
        return ResponseEntity.ok(bookingresponse.from(cancelled));
    }

    @PatchMapping("/admin/{id}/driver")
    public ResponseEntity<?> assignDriver(
            @PathVariable Integer id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        if (!isAdmin(request)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Forbidden"));
        }
        Object raw = body.get("driverId");
        if (!body.containsKey("driverId") || (raw != null && !(raw instanceof Integer))) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "driverId is required: an integer, or null to unassign."));
        }
        try {
            booking saved = bookingService.assignDriver(id, (Integer) raw);
            auditIfAdmin(request, "ASSIGN_DRIVER", id, "driverId=" + raw);
            return ResponseEntity.ok(bookingresponse.from(saved));
        } catch (resourcenotfoundexception ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", ex.getMessage()));
        } catch (driverservice.DriverConflictException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", ex.getMessage()));
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteBooking(@PathVariable Integer id, HttpServletRequest request) {
        bookingService.deleteBooking(id);
        auditIfAdmin(request, "DELETE_BOOKING", id, "Deleted booking");
        return ResponseEntity.noContent().build();
    }

    private void auditIfAdmin(HttpServletRequest request, String action, Integer bookingId, String details) {
        if (isAdmin(request)) {
            auditLogger.logCurrentAdmin(action, "BOOKING", String.valueOf(bookingId), details);
        }
    }

    private Integer sessionUserId(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session != null ? (Integer) session.getAttribute(authfilter.SESSION_USER_ID) : null;
    }

    private boolean isAdmin(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session != null && "ADMIN".equals(session.getAttribute(authfilter.SESSION_USER_ROLE));
    }

    public static class bookingrequest {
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
        public contactinfo contact;
    }

    public static class bookingresponse {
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
        public contactinfo contact;

        public static bookingresponse from(booking b) {
            bookingresponse r = new bookingresponse();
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
            contactinfo c = new contactinfo();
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

    public static class contactinfo {
        public String name = "";
        public String phone = "";
        public String email = "";
        public String license = "";
    }
}
