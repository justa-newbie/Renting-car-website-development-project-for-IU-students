package com.carrenting.car_renting.controller;

import com.carrenting.car_renting.dao.discountdao;
import com.carrenting.car_renting.model.discount;
import com.carrenting.car_renting.service.discountservice;
import com.carrenting.car_renting.util.auditlogger;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/discounts", "/api/coupons"})
public class discountcontroller {

    private final discountservice discountService;
    private final discountdao discountDao;
    private final auditlogger auditLogger;

    public discountcontroller(
            discountservice discountService,
            discountdao discountDao,
            auditlogger auditLogger) {
        this.discountService = discountService;
        this.discountDao = discountDao;
        this.auditLogger = auditLogger;
    }

    @GetMapping
    public List<discount> getActiveDiscounts() {
        return discountService.getActiveDiscounts();
    }

    @GetMapping("/active")
    public List<discount> getCurrentlyValidDiscounts() {
        LocalDateTime now = LocalDateTime.now();
        return discountDao.findByIsActiveTrueAndValidFromLessThanEqualAndValidToGreaterThanEqual(now, now);
    }

    @GetMapping("/all")
    public List<discount> getAllDiscounts() {
        return discountService.getAllDiscounts(Pageable.unpaged()).getContent();
    }

    @GetMapping("/{id}")
    public ResponseEntity<discount> getDiscountById(@PathVariable Integer id) {
        return ResponseEntity.ok(discountService.getDiscountById(id));
    }

    @GetMapping("/code/{code}")
    public ResponseEntity<?> getDiscountByCode(@PathVariable String code) {
        String normalizedCode = normalize(code);
        if (normalizedCode == null || normalizedCode.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "code", "COUPON_INVALID",
                    "message", "Discount code is required."
            ));
        }
        return discountDao.findByCode(normalizedCode)
                .map(ResponseEntity::<Object>ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                        "code", "COUPON_NOT_FOUND",
                        "message", "Discount code not found."
                )));
    }

    @PostMapping("/check")
    public ResponseEntity<?> checkDiscount(@RequestBody Map<String, Object> body) {
        String rawCode = body.get("code") != null ? String.valueOf(body.get("code")).trim() : "";
        if (rawCode.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "code", "COUPON_INVALID",
                    "message", "Discount code is required."
            ));
        }
        String code = rawCode.toUpperCase();

        BigDecimal subtotal;
        try {
            subtotal = body.get("subtotal") != null
                    ? new BigDecimal(String.valueOf(body.get("subtotal")))
                    : BigDecimal.ZERO;
        } catch (NumberFormatException ex) {
            return ResponseEntity.badRequest().body(Map.of(
                    "code", "INVALID_SUBTOTAL",
                    "message", "Subtotal must be a valid number."
            ));
        }

        BigDecimal discountAmount = discountService.calculateDiscountAmount(code, subtotal);
        discount found = discountService.getDiscountByCode(code);
        return ResponseEntity.ok(Map.of(
                "discount", found,
                "discountAmount", discountAmount
        ));
    }

    @PostMapping
    public ResponseEntity<?> createDiscount(@RequestBody discount discount) {
        if (discount.getCode() != null) {
            discount.setCode(discount.getCode().trim().toUpperCase());
        }
        if (discount.getType() != null) {
            discount.setType(discount.getType().trim().toUpperCase());
        }
        try {
            discount created = discountService.createDiscount(discount);
            auditLogger.logCurrentAdmin("CREATE_DISCOUNT", "DISCOUNT", String.valueOf(created.getDiscountId()),
                    "Created discount " + created.getCode());
            return ResponseEntity.status(HttpStatus.CREATED).body(created);
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "code", "DUPLICATE_DISCOUNT",
                    "message", "Discount code already exists."
            ));
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updateDiscount(@PathVariable Integer id, @RequestBody discount updated) {
        if (updated.getCode() != null) {
            updated.setCode(updated.getCode().trim().toUpperCase());
        }
        if (updated.getType() != null) {
            updated.setType(updated.getType().trim().toUpperCase());
        }
        try {
            discount saved = discountService.updateDiscount(id, updated);
            auditLogger.logCurrentAdmin("UPDATE_DISCOUNT", "DISCOUNT", String.valueOf(id),
                    "Updated discount " + saved.getCode());
            return ResponseEntity.ok(saved);
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "code", "DUPLICATE_DISCOUNT",
                    "message", "Discount code already exists."
            ));
        }
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<?> updateDiscountStatus(
            @PathVariable Integer id,
            @RequestParam boolean active) {
        discount existing = discountDao.findById(id).orElse(null);
        if (existing == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                    "code", "DISCOUNT_NOT_FOUND",
                    "message", "Discount not found."
            ));
        }
        existing.setActive(active);
        discount saved = discountDao.save(existing);
        auditLogger.logCurrentAdmin("SET_DISCOUNT_STATUS", "DISCOUNT", String.valueOf(id),
                "Set active=" + active);
        return ResponseEntity.ok(saved);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteDiscount(@PathVariable Integer id) {
        try {
            discountService.deleteDiscount(id);
            auditLogger.logCurrentAdmin("DELETE_DISCOUNT", "DISCOUNT", String.valueOf(id), "Deleted discount");
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "code", "DISCOUNT_IN_USE",
                    "message", "Cannot delete a discount that is in use."
            ));
        }
    }

    private static String normalize(String value) {
        return value == null ? null : value.trim().toUpperCase();
    }
}
