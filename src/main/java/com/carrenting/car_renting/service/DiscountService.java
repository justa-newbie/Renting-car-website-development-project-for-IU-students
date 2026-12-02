package com.carrenting.car_renting.service;

import com.carrenting.car_renting.model.Discount;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;

public interface DiscountService {

    Page<Discount> getAllDiscounts(Pageable pageable);

    List<Discount> getActiveDiscounts();

    Page<Discount> getActiveDiscounts(Pageable pageable);

    Discount getDiscountById(Integer id);

    Discount getDiscountByCode(String code);

    BigDecimal calculateDiscountAmount(String code, BigDecimal subtotal);

    Discount createDiscount(Discount discount);

    Discount updateDiscount(Integer id, Discount updated);

    void deleteDiscount(Integer id);
}
