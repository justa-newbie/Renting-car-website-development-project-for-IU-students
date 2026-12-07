package com.carrenting.car_renting.dao;

import com.carrenting.car_renting.model.discount;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface discountdao extends JpaRepository<discount, Integer> {

    Optional<discount> findByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCase(String code);

    List<discount> findByActiveTrue();

    Page<discount> findByActiveTrue(Pageable pageable);
}
