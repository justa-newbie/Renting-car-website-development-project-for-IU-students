package com.carrenting.car_renting.dao;

import com.carrenting.car_renting.model.Discount;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DiscountDao extends JpaRepository<Discount, Integer> {

    Optional<Discount> findByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCase(String code);

    List<Discount> findByActiveTrue();

    Page<Discount> findByActiveTrue(Pageable pageable);
}
