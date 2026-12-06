package com.carrenting.car_renting.dao;

import com.carrenting.car_renting.model.discount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface discountdao extends JpaRepository<discount, Integer> {
    Optional<discount> findByCode(String code);

    List<discount> findByIsActive(boolean isActive);

    List<discount> findByIsActiveTrueAndValidFromLessThanEqualAndValidToGreaterThanEqual(
            LocalDateTime now, LocalDateTime sameNow);

    boolean existsByCode(String code);

    boolean existsByCodeAndDiscountIdNot(String code, Integer discountId);
}
