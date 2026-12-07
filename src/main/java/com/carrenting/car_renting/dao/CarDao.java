package com.carrenting.car_renting.dao;

import com.carrenting.car_renting.model.Car;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CarDao extends JpaRepository<Car, Integer> {

    Optional<Car> findByPlate(String plate);

    boolean existsByPlate(String plate);

    Page<Car> findByStatus(String status, Pageable pageable);

    Page<Car> findByCityIgnoreCase(String city, Pageable pageable);

    Page<Car> findByTypeIgnoreCase(String type, Pageable pageable);
}
