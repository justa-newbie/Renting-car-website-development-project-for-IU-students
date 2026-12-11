package com.carrenting.car_renting.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.carrenting.car_renting.model.discount;

public interface discountservice {

    Page<discount> getAllDiscounts(Pageable pageable);

    List<discount> getActiveDiscounts();

    Page<discount> getActiveDiscounts(Pageable pageable);

    discount getDiscountById(Integer id);

    discount getDiscountByCode(String code);

    BigDecimal calculateDiscountAmount(String code, BigDecimal subtotal);

    discount createDiscount(discount discount);

    discount updateDiscount(Integer id, discount updated);

    void deleteDiscount(Integer id);

    CouponCheckResult checkCoupon(String code, BigDecimal subtotal);

    CouponCheckResult checkCoupon(String code, BigDecimal subtotal, LocalDateTime at);

    record CouponCheckResult(
            boolean valid,
            String code,
            String reason,
            String message,
            Integer discountId,
            String discountType,
            BigDecimal discountValue,
            BigDecimal subtotal,
            BigDecimal discountAmount,
            BigDecimal finalTotal,
            LocalDateTime validFrom,
            LocalDateTime validTo) {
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
}
