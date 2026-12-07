package com.carrenting.car_renting.service;

import com.carrenting.car_renting.model.discount;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;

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
}
