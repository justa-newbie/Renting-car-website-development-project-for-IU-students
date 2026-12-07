package com.carrenting.car_renting.controller;

import com.carrenting.car_renting.dao.bookingdao;
import com.carrenting.car_renting.model.booking;
import com.carrenting.car_renting.model.car;
import com.carrenting.car_renting.service.carservice;
import com.carrenting.car_renting.util.auditlogger;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/cars")
public class carcontroller {

    private static final Set<String> ACTIVE_BOOKING_STATUSES = Set.of("PENDING", "CONFIRMED", "ONGOING");

    private final carservice carService;
    private final bookingdao bookingDao;
    private final auditlogger auditLogger;

    public carcontroller(carservice carService, bookingdao bookingDao, auditlogger auditLogger) {
        this.carService = carService;
        this.bookingDao = bookingDao;
        this.auditLogger = auditLogger;
    }

    @GetMapping
    public List<car> getCars(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String type) {
        if (status != null && !status.isBlank()) {
            return carService.getCarsByStatus(status.trim().toUpperCase(), Pageable.unpaged()).getContent();
        }
        if (city != null && !city.isBlank()) {
            return carService.getCarsByCity(city.trim(), Pageable.unpaged()).getContent();
        }
        if (type != null && !type.isBlank()) {
            return carService.getCarsByType(type.trim(), Pageable.unpaged()).getContent();
        }
        return carService.getAllCars(Pageable.unpaged()).getContent();
    }

    @GetMapping("/{id}")
    public ResponseEntity<car> getCarById(@PathVariable Integer id) {
        return ResponseEntity.ok(carService.getCarById(id));
    }

    @GetMapping("/{id}/busy-dates")
    public ResponseEntity<List<Map<String, Object>>> getBusyDates(@PathVariable Integer id) {
        carService.getCarById(id);
        List<booking> bookings = bookingDao.findByCar_CarId(id);
        List<Map<String, Object>> ranges = bookings.stream()
                .filter(b -> b.getStatus() != null && ACTIVE_BOOKING_STATUSES.contains(b.getStatus().toUpperCase()))
                .map(b -> Map.<String, Object>of(
                        "from", b.getStartDate().toString(),
                        "to", b.getEndDate().toString()
                ))
                .toList();
        return ResponseEntity.ok(ranges);
    }

    @PostMapping
    public ResponseEntity<car> createCar(@RequestBody car car) {
        if (car.getStatus() != null) {
            car.setStatus(car.getStatus().trim().toUpperCase());
        }
        car created = carService.createCar(car);
        auditLogger.logCurrentAdmin("CREATE_CAR", "CAR", String.valueOf(created.getCarId()),
                "Created car " + created.getBrand() + " " + created.getModel());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<car> updateCar(@PathVariable Integer id, @RequestBody car updated) {
        if (updated.getStatus() != null) {
            updated.setStatus(updated.getStatus().trim().toUpperCase());
        }
        car saved = carService.updateCar(id, updated);
        auditLogger.logCurrentAdmin("UPDATE_CAR", "CAR", String.valueOf(id),
                "Updated car " + saved.getBrand() + " " + saved.getModel());
        return ResponseEntity.ok(saved);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteCar(@PathVariable Integer id) {
        boolean hasActiveBooking = bookingDao.findByCar_CarId(id).stream()
                .anyMatch(b -> b.getStatus() != null && ACTIVE_BOOKING_STATUSES.contains(b.getStatus().toUpperCase()));
        if (hasActiveBooking) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "code", "CAR_HAS_BOOKINGS",
                    "message", "Cannot delete a car with active bookings."
            ));
        }
        carService.deleteCar(id);
        auditLogger.logCurrentAdmin("DELETE_CAR", "CAR", String.valueOf(id), "Deleted car");
        return ResponseEntity.noContent().build();
    }
}
