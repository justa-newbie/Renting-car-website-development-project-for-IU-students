package com.carrenting.car_renting.controller;

import com.carrenting.car_renting.model.Discount;
import com.carrenting.car_renting.service.DiscountService;
import com.carrenting.car_renting.util.auditlogger;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/discounts", "/api/coupons"})
public class DiscountController {

    private final DiscountService discountService;
    private final auditlogger auditLogger;

    public DiscountController(DiscountService discountService, auditlogger auditLogger) {
        this.discountService = discountService;
        this.auditLogger = auditLogger;
    }

    @GetMapping
    public List<Discount> getActiveDiscounts() {
        return discountService.getActiveDiscounts();
    }

    @GetMapping("/all")
    public List<Discount> getAllDiscounts() {
        return discountService.getAllDiscounts(Pageable.unpaged()).getContent();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Discount> getDiscountById(@PathVariable Integer id) {
        return ResponseEntity.ok(discountService.getDiscountById(id));
    }

    @PostMapping("/check")
    public ResponseEntity<?> checkDiscount(@RequestBody Map<String, Object> body) {
        String code = body.get("code") != null ? String.valueOf(body.get("code")).trim() : "";
        if (code.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("code", "COUPON_INVALID", "message", "Discount code is required."));
        }
        BigDecimal subtotal = body.get("subtotal") != null
                ? new BigDecimal(String.valueOf(body.get("subtotal")))
                : BigDecimal.ZERO;

        BigDecimal discountAmount = discountService.calculateDiscountAmount(code, subtotal);
        Discount discount = discountService.getDiscountByCode(code);
        return ResponseEntity.ok(Map.of(
                "discount", discount,
                "discountAmount", discountAmount
        ));
    }

    @PostMapping
    public ResponseEntity<Discount> createDiscount(@RequestBody Discount discount) {
        if (discount.getType() != null) {
            discount.setType(discount.getType().trim().toUpperCase());
        }
        Discount created = discountService.createDiscount(discount);
        auditLogger.logCurrentAdmin("CREATE_DISCOUNT", "DISCOUNT", String.valueOf(created.getDiscountId()),
                "Created discount " + created.getCode());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Discount> updateDiscount(@PathVariable Integer id, @RequestBody Discount updated) {
        if (updated.getType() != null) {
            updated.setType(updated.getType().trim().toUpperCase());
        }
        Discount saved = discountService.updateDiscount(id, updated);
        auditLogger.logCurrentAdmin("UPDATE_DISCOUNT", "DISCOUNT", String.valueOf(id),
                "Updated discount " + saved.getCode());
        return ResponseEntity.ok(saved);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteDiscount(@PathVariable Integer id) {
        discountService.deleteDiscount(id);
        auditLogger.logCurrentAdmin("DELETE_DISCOUNT", "DISCOUNT", String.valueOf(id), "Deleted discount");
        return ResponseEntity.noContent().build();
    }
}
