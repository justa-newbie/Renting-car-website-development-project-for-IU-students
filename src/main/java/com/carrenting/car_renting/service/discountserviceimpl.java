package com.carrenting.car_renting.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.carrenting.car_renting.dao.discountdao;
import com.carrenting.car_renting.exception.resourcenotfoundexception;
import com.carrenting.car_renting.model.discount;

@Service
@Transactional(readOnly = true)
public class discountserviceimpl implements discountservice {

    private static final int MAX_CODE_LENGTH = 40;
    private static final int MONEY_PRECISION = 12;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal ZERO_AMOUNT = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final discountdao discountDao;

    public discountserviceimpl(discountdao discountDao) {
        this.discountDao = discountDao;
    }

    @Override
    public Page<discount> getAllDiscounts(Pageable pageable) {
        return discountDao.findAll(pageable);
    }

    @Override
    public List<discount> getActiveDiscounts() {
        return discountDao.findByActiveTrue();
    }

    @Override
    public Page<discount> getActiveDiscounts(Pageable pageable) {
        return discountDao.findByActiveTrue(pageable);
    }

    @Override
    public discount getDiscountById(Integer id) {
        return discountDao.findById(id)
                .orElseThrow(() -> new resourcenotfoundexception("Discount", "id", id));
    }

    @Override
    public discount getDiscountByCode(String code) {
        return discountDao.findByCodeIgnoreCase(code)
                .orElseThrow(() -> new resourcenotfoundexception("Discount", "code", code));
    }

    @Override
    public BigDecimal calculateDiscountAmount(String code, BigDecimal subtotal) {
        discount discount = getDiscountByCode(code);
        validateDiscount(discount, subtotal);

        BigDecimal amount;
        if ("PERCENT".equalsIgnoreCase(discount.getType()) || "PERCENTAGE".equalsIgnoreCase(discount.getType())) {
            amount = subtotal.multiply(discount.getValue())
                    .divide(HUNDRED, 2, RoundingMode.HALF_UP);
            if (discount.getMaxDiscount() != null
                    && discount.getMaxDiscount().compareTo(BigDecimal.ZERO) > 0
                    && amount.compareTo(discount.getMaxDiscount()) > 0) {
                amount = discount.getMaxDiscount();
            }
        } else {
            amount = discount.getValue();
        }
        return amount.min(subtotal);
    }

    @Override
    @Transactional
    public discount createDiscount(discount discount) {
        validateDiscountInput(discount);
        if (discountDao.existsByCodeIgnoreCase(discount.getCode())) {
            throw new IllegalArgumentException("Discount code already exists: " + discount.getCode());
        }
        discount.setCode(discount.getCode().toUpperCase());
        return discountDao.save(discount);
    }

    @Override
    @Transactional
    public discount updateDiscount(Integer id, discount updated) {
        validateDiscountInput(updated);
        discount existing = getDiscountById(id);
        existing.setCode(updated.getCode().toUpperCase());
        existing.setType(updated.getType());
        existing.setValue(updated.getValue());
        existing.setMaxDiscount(updated.getMaxDiscount());
        existing.setMinTotal(updated.getMinTotal());
        existing.setExpiresAt(updated.getExpiresAt());
        existing.setUsageLimit(updated.getUsageLimit());
        existing.setActive(updated.isActive());
        existing.setDescription(updated.getDescription());
        return discountDao.save(existing);
    }

    @Override
    @Transactional
    public void deleteDiscount(Integer id) {
        if (!discountDao.existsById(id)) {
            throw new resourcenotfoundexception("Discount", "id", id);
        }
        discountDao.deleteById(id);
    }

    @Override
    public CouponCheckResult checkCoupon(String code, BigDecimal subtotal) {
        return checkCoupon(code, subtotal, LocalDateTime.now());
    }

    @Override
    public CouponCheckResult checkCoupon(String code, BigDecimal subtotal, LocalDateTime at) {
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

        LocalDateTime evaluationTime = (at != null) ? at : LocalDateTime.now();
        discount found = discountDao.findByCodeIgnoreCase(normalizedCode).orElse(null);

        LocalDateTime validTo = resolveValidTo(found);
        LocalDateTime validFrom = null;

        if (found == null || !found.isActive()) {
            return rejected(normalizedCode, amount, "INVALID_CODE", "Coupon code is not valid.", null, null);
        }

        if (found.getExpiresAt() != null && evaluationTime.toLocalDate().isAfter(found.getExpiresAt())) {
            return rejected(normalizedCode, amount, "EXPIRED", "Coupon has expired.", validFrom, validTo);
        }

        if (found.getUsageLimit() != null && found.getUsageLimit() > 0
                && found.getUsedCount() >= found.getUsageLimit()) {
            return rejected(normalizedCode, amount, "USAGE_LIMIT_REACHED", "Coupon usage limit reached.", validFrom, validTo);
        }

        if (found.getMinTotal() != null && amount.compareTo(found.getMinTotal()) < 0) {
            return rejected(normalizedCode, amount, "MIN_TOTAL_NOT_MET",
                    "Order subtotal does not meet minimum requirement.", validFrom, validTo);
        }

        BigDecimal discountAmount = computeCouponAmount(found, amount);
        BigDecimal finalTotal = amount.subtract(discountAmount).max(ZERO_AMOUNT).setScale(2, RoundingMode.HALF_UP);

        return new CouponCheckResult(
                true,
                normalizedCode,
                null,
                "Coupon applied.",
                found.getDiscountId(),
                found.getType(),
                found.getValue(),
                amount,
                discountAmount,
                finalTotal,
                validFrom,
                validTo);
    }

    private void validateDiscount(discount discount, BigDecimal subtotal) {
        if (!discount.isActive()) {
            throw new IllegalArgumentException("Discount code is inactive: " + discount.getCode());
        }
        if (discount.getExpiresAt() != null && discount.getExpiresAt().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Discount code has expired: " + discount.getCode());
        }
        if (discount.getUsageLimit() != null && discount.getUsageLimit() > 0
                && discount.getUsedCount() >= discount.getUsageLimit()) {
            throw new IllegalArgumentException("Discount code usage limit reached: " + discount.getCode());
        }
        if (discount.getMinTotal() != null && subtotal.compareTo(discount.getMinTotal()) < 0) {
            throw new IllegalArgumentException("Order subtotal does not meet minimum requirement for code: " + discount.getCode());
        }
    }

    private void validateDiscountInput(discount discount) {
        if (discount.getValue() == null || discount.getValue().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Discount value must be greater than 0.");
        }
        if (("PERCENT".equalsIgnoreCase(discount.getType()) || "PERCENTAGE".equalsIgnoreCase(discount.getType()))
                && discount.getValue().compareTo(HUNDRED) > 0) {
            throw new IllegalArgumentException("Percentage discount cannot exceed 100.");
        }
        if (discount.getMaxDiscount() != null && discount.getMaxDiscount().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Max discount cannot be negative.");
        }
        if (discount.getMinTotal() != null && discount.getMinTotal().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Minimum order total cannot be negative.");
        }
        if (discount.getUsageLimit() != null && discount.getUsageLimit() < 0) {
            throw new IllegalArgumentException("Usage limit cannot be negative.");
        }
    }

    private static String normalizeCode(String code) {
        return code == null ? null : code.trim().toUpperCase(Locale.ROOT);
    }

    private static LocalDateTime resolveValidTo(discount d) {
        if (d == null || d.getExpiresAt() == null) {
            return null;
        }
        return LocalDateTime.of(d.getExpiresAt(), LocalTime.MAX);
    }

    private static BigDecimal computeCouponAmount(discount d, BigDecimal subtotal) {
        BigDecimal value = (d.getValue() == null) ? BigDecimal.ZERO : d.getValue();
        BigDecimal amount;
        if ("PERCENT".equalsIgnoreCase(d.getType()) || "PERCENTAGE".equalsIgnoreCase(d.getType())) {
            amount = subtotal.multiply(value).divide(HUNDRED, 2, RoundingMode.HALF_UP);
            if (d.getMaxDiscount() != null
                    && d.getMaxDiscount().compareTo(BigDecimal.ZERO) > 0
                    && amount.compareTo(d.getMaxDiscount()) > 0) {
                amount = d.getMaxDiscount().setScale(2, RoundingMode.HALF_UP);
            }
        } else {
            amount = value.setScale(2, RoundingMode.HALF_UP);
        }
        if (amount.signum() < 0) {
            amount = ZERO_AMOUNT;
        }
        if (amount.compareTo(subtotal) > 0) {
            amount = subtotal.setScale(2, RoundingMode.HALF_UP);
        }
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private static CouponCheckResult rejected(
            String code,
            BigDecimal subtotal,
            String reason,
            String message,
            LocalDateTime validFrom,
            LocalDateTime validTo) {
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
                validFrom,
                validTo);
    }
}
