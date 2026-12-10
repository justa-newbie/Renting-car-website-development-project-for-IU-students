package com.carrenting.car_renting.service;

import com.carrenting.car_renting.dao.discountdao;
import com.carrenting.car_renting.exception.ResourceNotFoundException;
import com.carrenting.car_renting.model.discount;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class DiscountServiceImpl implements DiscountService {

    private static final int MAX_CODE_LENGTH = 30;
    private static final int MONEY_PRECISION = 12; // bookings.base_price is DECIMAL(12, 2)
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal ZERO_AMOUNT = BigDecimal.ZERO.setScale(2);

    private final discountdao discountDao;

    public DiscountServiceImpl(discountdao discountDao) {
        this.discountDao = discountDao;
    }

    @Override
    public Page<discount> getAllDiscounts(Pageable pageable) {
        return discountDao.findAll(pageable);
    }

    @Override
    public List<discount> getActiveDiscounts() {
        LocalDateTime now = LocalDateTime.now();
        return discountDao.findByIsActiveTrueAndValidFromLessThanEqualAndValidToGreaterThanEqual(now, now);
    }

    @Override
    public Page<discount> getActiveDiscounts(Pageable pageable) {
        LocalDateTime now = LocalDateTime.now();
        return discountDao.findByIsActiveTrueAndValidFromLessThanEqualAndValidToGreaterThanEqual(now, now, pageable);
    }

    @Override
    public discount getDiscountById(Integer id) {
        return discountDao.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Discount", "id", id));
    }

    @Override
    public discount getDiscountByCode(String code) {
        String normalized = normalizeCode(code);
        if (normalized == null || normalized.isEmpty()) {
            throw new ResourceNotFoundException("Discount", "code", code);
        }
        return discountDao.findByCode(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("Discount", "code", code));
    }

    @Override
    public BigDecimal calculateDiscountAmount(String code, BigDecimal subtotal) {
        CouponCheckResult result = checkCoupon(code, subtotal);
        if (!result.valid()) {
            throw new IllegalArgumentException(result.message());
        }
        return result.discountAmount();
    }

    @Override
    @Transactional
    public discount createDiscount(discount newDiscount) {
        String code = normalizeCode(newDiscount.getCode());
        if (code == null || code.isEmpty()) {
            throw new IllegalArgumentException("Discount code is required.");
        }
        if (discountDao.existsByCode(code)) {
            throw new IllegalArgumentException("Discount code already exists: " + code);
        }
        newDiscount.setDiscountId(null);
        newDiscount.setCode(code);
        return discountDao.save(newDiscount);
    }

    @Override
    @Transactional
    public discount updateDiscount(Integer id, discount updated) {
        discount existing = getDiscountById(id);
        String code = normalizeCode(updated.getCode());
        if (code == null || code.isEmpty()) {
            throw new IllegalArgumentException("Discount code is required.");
        }
        if (discountDao.existsByCodeAndDiscountIdNot(code, id)) {
            throw new IllegalArgumentException("Discount code already exists: " + code);
        }
        existing.setCode(code);
        existing.setDiscountType(updated.getDiscountType());
        existing.setDiscountValue(updated.getDiscountValue());
        existing.setValidFrom(updated.getValidFrom());
        existing.setValidTo(updated.getValidTo());
        existing.setActive(updated.isActive());
        return discountDao.save(existing);
    }

    @Override
    @Transactional
    public void deleteDiscount(Integer id) {
        if (!discountDao.existsById(id)) {
            throw new ResourceNotFoundException("Discount", "id", id);
        }
        discountDao.deleteById(id);
    }

    @Override
    public CouponCheckResult checkCoupon(String code, BigDecimal subtotal) {
        return checkCoupon(code, subtotal, LocalDateTime.now());
    }

    @Override
    public CouponCheckResult checkCoupon(String code, BigDecimal subtotal, LocalDateTime at) {
        // ---- input validation (malformed request) ----
        Map<String, String> errors = new LinkedHashMap<>();

        String normalizedCode = normalizeCode(code);
        if (normalizedCode == null || normalizedCode.isEmpty() || normalizedCode.length() > MAX_CODE_LENGTH) {
            errors.put("code", "Coupon code is required (max " + MAX_CODE_LENGTH + " characters).");
        }

        BigDecimal amount = null;
        if (subtotal == null) {
            errors.put("subtotal", "Subtotal is required.");
        } else {
            amount = subtotal.setScale(2, RoundingMode.HALF_UP);
            if (amount.signum() <= 0) {
                errors.put("subtotal", "Subtotal must be greater than 0.");
            } else if (amount.precision() > MONEY_PRECISION) {
                errors.put("subtotal", "Subtotal is too large.");
            }
        }
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }

        // ---- business rules (reported as a result, not thrown) ----
        discount found = discountDao.findByCode(normalizedCode).orElse(null);

        // unknown and deactivated codes look the same, so disabled codes cannot be told apart from random ones
        if (found == null || !found.isActive()) {
            return rejected(normalizedCode, amount, "INVALID_CODE", "Coupon code is not valid.", null);
        }
        if (at.isBefore(found.getValidFrom())) {
            return rejected(normalizedCode, amount, "NOT_STARTED", "Coupon is not valid yet.", found);
        }
        if (at.isAfter(found.getValidTo())) {
            return rejected(normalizedCode, amount, "EXPIRED", "Coupon has expired.", found);
        }

        BigDecimal discountAmount = computeAmount(found, amount);
        return new CouponCheckResult(
                true,
                normalizedCode,
                null,
                "Coupon applied.",
                found.getDiscountId(),
                found.getDiscountType(),
                found.getDiscountValue(),
                amount,
                discountAmount,
                amount.subtract(discountAmount),
                found.getValidFrom(),
                found.getValidTo());
    }

    // ---- helpers ----

    private static String normalizeCode(String code) {
        return code == null ? null : code.trim().toUpperCase(Locale.ROOT);
    }

    /** PERCENTAGE: subtotal * value / 100, FIXED: value. Scale 2, HALF_UP, never more than the subtotal. */
    private static BigDecimal computeAmount(discount d, BigDecimal subtotal) {
        BigDecimal value = (d.getDiscountValue() == null) ? BigDecimal.ZERO : d.getDiscountValue();
        BigDecimal amount;
        if ("PERCENTAGE".equalsIgnoreCase(d.getDiscountType())) {
            amount = subtotal.multiply(value).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        } else {
            amount = value.setScale(2, RoundingMode.HALF_UP);
        }
        if (amount.signum() < 0) {
            amount = ZERO_AMOUNT;
        }
        if (amount.compareTo(subtotal) > 0) {
            amount = subtotal;
        }
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private static CouponCheckResult rejected(
            String code, BigDecimal subtotal, String reason, String message, discount found) {
        return new CouponCheckResult(
                false,
                code,
                reason,
                message,
                null,
                null,
                null,
                subtotal,
                ZERO_AMOUNT,
                subtotal,
                found == null ? null : found.getValidFrom(),
                found == null ? null : found.getValidTo());
    }
}
