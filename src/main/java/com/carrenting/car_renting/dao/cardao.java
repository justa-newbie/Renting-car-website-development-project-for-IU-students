package com.carrenting.car_renting.dao;

import com.carrenting.car_renting.model.car;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface cardao extends JpaRepository<car, Integer> {

    Optional<car> findByPlate(String plate);

    boolean existsByPlate(String plate);

    List<car> findByOwner_UserId(Integer userId);

    List<car> findByStatus(String status);

    Page<car> findByStatus(String status, Pageable pageable);

    Page<car> findByCityIgnoreCase(String city, Pageable pageable);

    Page<car> findByTypeIgnoreCase(String type, Pageable pageable);
}