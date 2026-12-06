package com.carrenting.car_renting.controller;

import com.carrenting.car_renting.dao.discountdao;
import com.carrenting.car_renting.model.discount;
import com.carrenting.car_renting.util.auditlogger;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/discounts")
public class discountcontroller {

    private static final Set<String> VALID_TYPES = Set.of("PERCENTAGE", "FIXED");

    private static final int CODE_MAX_LENGTH = 30;
    private static final int VALUE_PRECISION = 10;
    private static final BigDecimal MAX_PERCENTAGE = new BigDecimal("100");

    private final discountdao discountDao;
    private final auditlogger auditLogger;

    public discountcontroller(
            discountdao discountDao,
            auditlogger auditLogger) {
        this.discountDao = discountDao;
        this.auditLogger = auditLogger;
    }

    @GetMapping
    public List<discount> getAllDiscounts() {
        return discountDao.findAll();
    }

    @GetMapping("/active")
    public List<discount> getActiveDiscounts() {
        LocalDateTime now = LocalDateTime.now();
        return discountDao.findByIsActiveTrueAndValidFromLessThanEqualAndValidToGreaterThanEqual(now, now);
    }

    @GetMapping("/{id}")
    public ResponseEntity<discount> getDiscountById(@PathVariable Integer id) {
        return discountDao.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/code/{code}")
    public ResponseEntity<discount> getDiscountByCode(@PathVariable String code) {
        String normalizedCode = normalize(code);
        if (isBlank(normalizedCode)) {
            return ResponseEntity.badRequest().build();
        }
        return discountDao.findByCode(normalizedCode)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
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

    @PutMapping("/{id}")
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

    @PatchMapping("/{id}/status")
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

    @DeleteMapping("/{id}")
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
}
