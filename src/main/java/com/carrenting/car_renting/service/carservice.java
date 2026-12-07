package com.carrenting.car_renting.service;

import com.carrenting.car_renting.model.car;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface carservice {

    Page<car> getAllCars(Pageable pageable);

    Page<car> getCarsByStatus(String status, Pageable pageable);

    Page<car> getCarsByCity(String city, Pageable pageable);

    Page<car> getCarsByType(String type, Pageable pageable);

    car getCarById(Integer id);

    car createCar(car car);

    car updateCar(Integer id, car updated);

    void deleteCar(Integer id);
}
