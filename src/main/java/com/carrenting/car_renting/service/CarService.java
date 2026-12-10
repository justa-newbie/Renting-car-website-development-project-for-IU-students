package com.carrenting.car_renting.service;

import com.carrenting.car_renting.model.car;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

public interface CarService {

    Page<car> getAllCars(Pageable pageable);

    Page<car> getCarsByStatus(String status, Pageable pageable);

    car getCarById(Integer id);

    car createCar(car newCar);

    car updateCar(Integer id, car updated);

    void deleteCar(Integer id);

    /**
     * Time ranges in which the car is already taken (PENDING, CONFIRMED or ONGOING bookings)
     * that intersect [from, to), ordered by start.
     *
     * @throws com.carrenting.car_renting.exception.ResourceNotFoundException if the car does not exist
     */
    List<BusyRange> getBusyRanges(Integer carId, LocalDateTime from, LocalDateTime to);

    /** Public shape: no booking id and no renter information. */
    record BusyRange(LocalDateTime start, LocalDateTime end) {
    }
}
