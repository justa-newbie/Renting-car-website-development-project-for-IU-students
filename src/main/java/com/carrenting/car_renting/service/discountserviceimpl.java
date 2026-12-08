package com.carrenting.car_renting.service;

import com.carrenting.car_renting.dao.discountdao;
import com.carrenting.car_renting.exception.resourcenotfoundexception;
import com.carrenting.car_renting.model.discount;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class discountserviceimpl implements discountservice {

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
        if ("PERCENT".equalsIgnoreCase(discount.getType())) {
            amount = subtotal.multiply(discount.getValue())
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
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
        if ("PERCENT".equalsIgnoreCase(discount.getType())
                && discount.getValue().compareTo(BigDecimal.valueOf(100)) > 0) {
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
}
