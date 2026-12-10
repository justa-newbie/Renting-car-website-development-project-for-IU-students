package com.carrenting.car_renting.controller;

import com.carrenting.car_renting.dao.discountdao;
import com.carrenting.car_renting.model.discount;
import com.carrenting.car_renting.service.DiscountService;
import com.carrenting.car_renting.util.auditlogger;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Class-level base is /api (not /api/discounts) so the coupon check can also be served at /api/coupons/check.
// Every existing endpoint keeps its URL.
@RestController
@RequestMapping("/api")
public class discountcontroller {

    private static final Set<String> VALID_TYPES = Set.of("PERCENTAGE", "FIXED");

    private static final int CODE_MAX_LENGTH = 30;
    private static final int VALUE_PRECISION = 10;
    private static final BigDecimal MAX_PERCENTAGE = new BigDecimal("100");

    private final discountdao discountDao;
    private final DiscountService discountService;
    private final auditlogger auditLogger;

    public discountcontroller(
            discountdao discountDao,
            DiscountService discountService,
            auditlogger auditLogger) {
        this.discountDao = discountDao;
        this.discountService = discountService;
        this.auditLogger = auditLogger;
    }

    public record couponcheckrequest(
            @NotBlank(message = "Coupon code is required.")
            @Size(max = 30, message = "Coupon code must be at most 30 characters.")
            String code,

            @NotNull(message = "Subtotal is required.")
            @DecimalMin(value = "0.01", message = "Subtotal must be greater than 0.")
            BigDecimal subtotal) {
    }

    /**
     * Coupon preview. Always 200 with {valid, reason, message, discountAmount, finalTotal, ...} for a
     * well-formed request, including rejected coupons (valid = false). 400 only for a malformed request.
     * Advisory only: POST /api/bookings recomputes the discount on the server.
     */
    @PostMapping({"/discounts/check", "/coupons/check"})
    public ResponseEntity<?> checkCoupon(
            @Valid @RequestBody couponcheckrequest body,
            BindingResult bindingResult) {
        if (bindingResult.hasErrors()) {
            return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Validation failed.",
                    toFieldErrors(bindingResult));
        }
        try {
            return ResponseEntity.ok(discountService.checkCoupon(body.code(), body.subtotal()));
        } catch (DiscountService.ValidationException ex) {
            return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Validation failed.", ex.getFieldErrors());
        }
    }

    @GetMapping("/discounts")
    public List<discount> getAllDiscounts() {
        return discountDao.findAll();
    }

    @GetMapping("/discounts/active")
    public List<discount> getActiveDiscounts() {
        LocalDateTime now = LocalDateTime.now();
        return discountDao.findByIsActiveTrueAndValidFromLessThanEqualAndValidToGreaterThanEqual(now, now);
    }

    @GetMapping("/discounts/{id}")
    public ResponseEntity<discount> getDiscountById(@PathVariable Integer id) {
        return discountDao.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/discounts/code/{code}")
    public ResponseEntity<discount> getDiscountByCode(@PathVariable String code) {
        String normalizedCode = normalize(code);
        if (isBlank(normalizedCode)) {
            return ResponseEntity.badRequest().build();
        }
        return discountDao.findByCode(normalizedCode)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/discounts")
    public ResponseEntity<discount> createDiscount(@RequestBody discount newDiscount) {
        if (!normalizeAndValidate(newDiscount)) {
            return ResponseEntity.badRequest().build();
        }
        if (discountDao.existsByCode(newDiscount.getCode())) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }

        newDiscount.setDiscountId(null);

        try {
            discount saved = discountDao.saveAndFlush(newDiscount);
            auditLogger.logCurrentAdmin("CREATE_DISCOUNT", "DISCOUNT", String.valueOf(saved.getDiscountId()),
                    "Created discount code=" + saved.getCode()
                            + " type=" + saved.getDiscountType()
                            + " value=" + saved.getDiscountValue());
            return ResponseEntity.status(HttpStatus.CREATED).body(saved);
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
    }

    @PutMapping("/discounts/{id}")
    public ResponseEntity<discount> updateDiscount(
            @PathVariable Integer id,
            @RequestBody discount updated) {
        discount existing = discountDao.findById(id).orElse(null);
        if (existing == null) {
            return ResponseEntity.notFound().build();
        }
        if (!normalizeAndValidate(updated)) {
            return ResponseEntity.badRequest().build();
        }
        if (discountDao.existsByCodeAndDiscountIdNot(updated.getCode(), id)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }

        // active flag is intentionally not changed here (it has its own endpoint)
        existing.setCode(updated.getCode());
        existing.setDiscountType(updated.getDiscountType());
        existing.setDiscountValue(updated.getDiscountValue());
        existing.setValidFrom(updated.getValidFrom());
        existing.setValidTo(updated.getValidTo());

        try {
            discount saved = discountDao.saveAndFlush(existing);
            auditLogger.logCurrentAdmin("UPDATE_DISCOUNT", "DISCOUNT", String.valueOf(id),
                    "Updated discount code=" + saved.getCode());
            return ResponseEntity.ok(saved);
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
    }

    @PatchMapping("/discounts/{id}/status")
    public ResponseEntity<discount> updateDiscountStatus(
            @PathVariable Integer id,
            @RequestParam boolean active) {
        discount existing = discountDao.findById(id).orElse(null);
        if (existing == null) {
            return ResponseEntity.notFound().build();
        }
        existing.setActive(active);
        discount saved = discountDao.save(existing);
        auditLogger.logCurrentAdmin("SET_DISCOUNT_STATUS", "DISCOUNT", String.valueOf(id),
                "Set active=" + active);
        return ResponseEntity.ok(saved);
    }

    @DeleteMapping("/discounts/{id}")
    public ResponseEntity<Void> deleteDiscount(@PathVariable Integer id) {
        if (!discountDao.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        try {
            discountDao.deleteById(id);
            discountDao.flush();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
        auditLogger.logCurrentAdmin("DELETE_DISCOUNT", "DISCOUNT", String.valueOf(id), "Deleted discount");
        return ResponseEntity.noContent().build();
    }

    // ---- helpers ----

    private static String normalize(String value) {
        return value == null ? null : value.trim().toUpperCase();
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    /**
     * Trims/normalizes the incoming discount in place and validates it.
     * Returns false if any field is missing, too long, out of range or not an allowed value.
     */
    private static boolean normalizeAndValidate(discount d) {
        if (d == null
                || isBlank(d.getCode())
                || isBlank(d.getDiscountType())
                || d.getDiscountValue() == null
                || d.getValidFrom() == null
                || d.getValidTo() == null) {
            return false;
        }

        String code = normalize(d.getCode());
        String type = normalize(d.getDiscountType());

        if (code.length() > CODE_MAX_LENGTH || !VALID_TYPES.contains(type)) {
            return false;
        }

        BigDecimal value = d.getDiscountValue().setScale(2, RoundingMode.HALF_UP);
        if (value.signum() <= 0 || value.precision() > VALUE_PRECISION) {
            return false;
        }
        if ("PERCENTAGE".equals(type) && value.compareTo(MAX_PERCENTAGE) > 0) {
            return false;
        }

        if (!d.getValidTo().isAfter(d.getValidFrom())) {
            return false;
        }

        d.setCode(code);
        d.setDiscountType(type);
        d.setDiscountValue(value);
        return true;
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
