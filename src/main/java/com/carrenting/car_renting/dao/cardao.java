package com.carrenting.car_renting.dao;

import com.carrenting.car_renting.model.car;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface cardao extends JpaRepository<car, Integer> {
    List<car> findByOwner_UserId(Integer userId);

    Optional<car> findByLicensePlate(String licensePlate);

    List<car> findByStatus(String status);

    boolean existsByLicensePlate(String licensePlate);

    boolean existsByLicensePlateAndCarIdNot(String licensePlate, Integer carId);
}
