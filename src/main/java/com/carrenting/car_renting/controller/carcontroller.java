package com.carrenting.car_renting.controller;

import com.carrenting.car_renting.dao.bookingdao;
import com.carrenting.car_renting.dao.cardao;
import com.carrenting.car_renting.dao.ownerdao;
import com.carrenting.car_renting.model.booking;
import com.carrenting.car_renting.model.car;
import com.carrenting.car_renting.model.owner;
import com.carrenting.car_renting.service.carservice;
import com.carrenting.car_renting.util.auditlogger;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/cars")
public class carcontroller {

    private static final Set<String> ACTIVE_BOOKING_STATUSES = Set.of("PENDING", "CONFIRMED", "ONGOING");
    private static final Set<String> VALID_STATUSES = Set.of("ACTIVE", "PENDING", "MAINTENANCE", "AVAILABLE", "RENTED", "INACTIVE");

    private static final long DEFAULT_BUSY_WINDOW_DAYS = 180;
    private static final long MAX_BUSY_WINDOW_DAYS = 366;

    private final carservice carService;
    private final bookingdao bookingDao;
    private final cardao carDao;
    private final ownerdao ownerDao;
    private final auditlogger auditLogger;

    public carcontroller(
            carservice carService,
            bookingdao bookingDao,
            cardao carDao,
            ownerdao ownerDao,
            auditlogger auditLogger) {
        this.carService = carService;
        this.bookingDao = bookingDao;
        this.carDao = carDao;
        this.ownerDao = ownerDao;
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
    public ResponseEntity<?> getBusyDates(
            @PathVariable Integer id,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {
        carService.getCarById(id);

        LocalDateTime windowStart = null;
        LocalDateTime windowEnd = null;
        boolean hasCustomWindow = !isBlank(from) || !isBlank(to);

        if (hasCustomWindow) {
            try {
                windowStart = isBlank(from) ? LocalDateTime.now() : parseBoundary(from, false);
                windowEnd = isBlank(to) ? windowStart.plusDays(DEFAULT_BUSY_WINDOW_DAYS) : parseBoundary(to, true);
            } catch (DateTimeParseException ex) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid from/to date format."));
            }
            if (!windowEnd.isAfter(windowStart)
                    || ChronoUnit.DAYS.between(windowStart, windowEnd) > MAX_BUSY_WINDOW_DAYS) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid date window."));
            }
        }

        final LocalDateTime startBound = windowStart;
        final LocalDateTime endBound = windowEnd;

        List<booking> bookings = bookingDao.findByCar_CarId(id);
        List<Map<String, Object>> ranges = bookings.stream()
                .filter(b -> b.getStatus() != null && ACTIVE_BOOKING_STATUSES.contains(b.getStatus().toUpperCase()))
                .filter(b -> {
                    if (!hasCustomWindow) {
                        return true;
                    }
                    LocalDateTime bStart = b.getStartDate() != null ? b.getStartDate().atStartOfDay() : null;
                    LocalDateTime bEnd = b.getEndDate() != null ? b.getEndDate().plusDays(1).atStartOfDay() : null;
                    if (bStart == null || bEnd == null) {
                        return true;
                    }
                    return bStart.isBefore(endBound) && bEnd.isAfter(startBound);
                })
                .map(b -> Map.<String, Object>of(
                        "from", b.getStartDate().toString(),
                        "to", b.getEndDate().toString()
                ))
                .toList();
        return ResponseEntity.ok(ranges);
    }

    @GetMapping("/owner/{userId}")
    public List<car> getCarsByOwnerId(@PathVariable Integer userId) {
        return carDao.findByOwner_UserId(userId);
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<?> getCarsByStatus(@PathVariable String status) {
        String normalizedStatus = normalize(status);
        if (normalizedStatus == null || !VALID_STATUSES.contains(normalizedStatus)) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid status: " + status));
        }
        return ResponseEntity.ok(carService.getCarsByStatus(normalizedStatus, Pageable.unpaged()).getContent());
    }

    @PostMapping
    public ResponseEntity<car> createCar(@RequestBody car car) {
        if (car.getStatus() != null) {
            car.setStatus(car.getStatus().trim().toUpperCase());
        }
        if (car.getOwnerIdInput() != null) {
            ownerDao.findById(car.getOwnerIdInput()).ifPresent(car::setOwner);
        }
        car created = carService.createCar(car);
        auditLogger.logCurrentAdmin("CREATE_CAR", "CAR", String.valueOf(created.getCarId()),
                "Created car " + created.getBrand() + " " + created.getModel());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/owner/{userId}")
    public ResponseEntity<?> createCarForOwner(
            @PathVariable Integer userId,
            @RequestBody car newCar) {
        owner foundOwner = ownerDao.findById(userId).orElse(null);
        if (foundOwner == null) {
            return ResponseEntity.notFound().build();
        }
        if (newCar == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Car payload is required."));
        }
        if (newCar.getStatus() != null) {
            newCar.setStatus(newCar.getStatus().trim().toUpperCase());
        }
        newCar.setOwner(foundOwner);
        try {
            car created = carService.createCar(newCar);
            auditLogger.logCurrentAdmin("CREATE_CAR", "CAR", String.valueOf(created.getCarId()),
                    "Created car for ownerId=" + userId);
            return ResponseEntity.status(HttpStatus.CREATED).body(created);
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "Duplicate car data."));
        }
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

    @PatchMapping("/{id}/status")
    public ResponseEntity<?> updateCarStatus(
            @PathVariable Integer id,
            @RequestParam String status) {
        String normalizedStatus = normalize(status);
        if (normalizedStatus == null || !VALID_STATUSES.contains(normalizedStatus)) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid status: " + status));
        }
        car existing = carService.getCarById(id);
        existing.setStatus(normalizedStatus);
        car saved = carDao.save(existing);
        auditLogger.logCurrentAdmin("SET_CAR_STATUS", "CAR", String.valueOf(id),
                "Set status=" + normalizedStatus);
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

    private static String normalize(String value) {
        return value == null ? null : value.trim().toUpperCase();
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static LocalDateTime parseBoundary(String value, boolean dateIsInclusive) {
        String v = value.trim();
        if (v.length() == 10) {
            LocalDate date = LocalDate.parse(v);
            return dateIsInclusive ? date.plusDays(1).atStartOfDay() : date.atStartOfDay();
        }
        return LocalDateTime.parse(v);
    }
}
