package com.carrenting.car_renting.service;

import com.carrenting.car_renting.model.discount;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public interface DiscountService {

    Page<discount> getAllDiscounts(Pageable pageable);

    /** Discounts that are active and inside their validity window right now. */
    List<discount> getActiveDiscounts();

    Page<discount> getActiveDiscounts(Pageable pageable);

    discount getDiscountById(Integer id);

    discount getDiscountByCode(String code);

    /**
     * Discount amount for a subtotal.
     *
     * @throws IllegalArgumentException if the coupon is not usable (same rules as checkCoupon)
     * @throws ValidationException      if code or subtotal are malformed
     */
    BigDecimal calculateDiscountAmount(String code, BigDecimal subtotal);

    discount createDiscount(discount newDiscount);

    discount updateDiscount(Integer id, discount updated);

    void deleteDiscount(Integer id);

    /**
     * Validates a coupon and previews the discount. Business rejections (unknown, inactive, not started,
     * expired) are returned as a result with valid=false, not thrown.
     *
     * @throws ValidationException if the code or subtotal are malformed
     */
    CouponCheckResult checkCoupon(String code, BigDecimal subtotal);

    /** Same as above, evaluated at the given moment (used by tests). */
    CouponCheckResult checkCoupon(String code, BigDecimal subtotal, LocalDateTime at);

    /**
     * reason is null when valid, otherwise one of INVALID_CODE, NOT_STARTED, EXPIRED.
     * Money fields are BigDecimal with scale 2; finalTotal = subtotal - discountAmount.
     */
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
