package com.carrenting.car_renting.service;

import com.carrenting.car_renting.model.Car;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface CarService {

    Page<Car> getAllCars(Pageable pageable);

    Page<Car> getCarsByStatus(String status, Pageable pageable);

    Page<Car> getCarsByCity(String city, Pageable pageable);

    Page<Car> getCarsByType(String type, Pageable pageable);

    Car getCarById(Integer id);

    Car createCar(Car car);

    Car updateCar(Integer id, Car updated);

    void deleteCar(Integer id);
}
