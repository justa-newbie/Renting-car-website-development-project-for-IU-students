package com.carrenting.car_renting.controller;

import com.carrenting.car_renting.dao.cardao;
import com.carrenting.car_renting.dao.ownerdao;
import com.carrenting.car_renting.exception.ResourceNotFoundException;
import com.carrenting.car_renting.model.car;
import com.carrenting.car_renting.model.owner;
import com.carrenting.car_renting.service.CarService;
import com.carrenting.car_renting.util.auditlogger;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/cars")
public class carcontroller {

    private static final Set<String> VALID_SEAT_CAPACITIES = Set.of("4", "6", "7", "16");
    private static final Set<String> VALID_FUEL_TYPES = Set.of("GASOLINE", "DIESEL", "ELECTRIC", "HYBRID");
    private static final Set<String> VALID_STATUSES = Set.of("AVAILABLE", "RENTED", "MAINTENANCE", "INACTIVE");

    private static final int PRICE_PER_DAY_PRECISION = 12;
    private static final int PRICE_PER_KM_PRECISION = 10;

    private static final long DEFAULT_BUSY_WINDOW_DAYS = 180;
    private static final long MAX_BUSY_WINDOW_DAYS = 366;

    private final cardao carDao;
    private final ownerdao ownerDao;
    private final auditlogger auditLogger;
    private final CarService carService;

    public carcontroller(
            cardao carDao,
            ownerdao ownerDao,
            auditlogger auditLogger,
            CarService carService) {
        this.carDao = carDao;
        this.ownerDao = ownerDao;
        this.auditLogger = auditLogger;
        this.carService = carService;
    }

    @GetMapping
    public List<car> getAllCars() {
        return carDao.findAll();
    }

    @GetMapping("/{id}")
    public ResponseEntity<car> getCarById(@PathVariable Integer id) {
        return carDao.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Time ranges in which the car is already booked (PENDING, CONFIRMED, ONGOING).
     * Optional from / to: ISO date (2026-12-31) or date-time (2026-12-31T08:00:00), without a zone.
     * Defaults to now .. now + 180 days; the window may be at most 366 days.
     * A date-only "to" is inclusive (covers the whole day).
     */
    @GetMapping("/{id}/busy-dates")
    public ResponseEntity<List<CarService.BusyRange>> getBusyDates(
            @PathVariable Integer id,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {
        LocalDateTime windowStart;
        LocalDateTime windowEnd;
        try {
            windowStart = isBlank(from) ? LocalDateTime.now() : parseBoundary(from, false);
            windowEnd = isBlank(to) ? windowStart.plusDays(DEFAULT_BUSY_WINDOW_DAYS) : parseBoundary(to, true);
        } catch (DateTimeParseException ex) {
            return ResponseEntity.badRequest().build();
        }
        if (!windowEnd.isAfter(windowStart)
                || ChronoUnit.DAYS.between(windowStart, windowEnd) > MAX_BUSY_WINDOW_DAYS) {
            return ResponseEntity.badRequest().build();
        }

        try {
            return ResponseEntity.ok(carService.getBusyRanges(id, windowStart, windowEnd));
        } catch (ResourceNotFoundException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/owner/{userId}")
    public List<car> getCarsByOwnerId(@PathVariable Integer userId) {
        return carDao.findByOwner_UserId(userId);
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<List<car>> getCarsByStatus(@PathVariable String status) {
        String normalizedStatus = normalize(status);
        if (!VALID_STATUSES.contains(normalizedStatus)) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(carDao.findByStatus(normalizedStatus));
    }

    @PostMapping("/owner/{userId}")
    public ResponseEntity<car> createCarForOwner(
            @PathVariable Integer userId,
            @RequestBody car newCar) {
        owner foundOwner = ownerDao.findById(userId).orElse(null);
        if (foundOwner == null) {
            return ResponseEntity.notFound().build();
        }
        if (!normalizeAndValidate(newCar)) {
            return ResponseEntity.badRequest().build();
        }
        if (carDao.existsByLicensePlate(newCar.getLicensePlate())) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }

        newCar.setCarId(null);
        newCar.setOwner(foundOwner);
        newCar.setStatus("AVAILABLE");

        try {
            car saved = carDao.saveAndFlush(newCar);
            auditLogger.logCurrentAdmin("CREATE_CAR", "CAR", String.valueOf(saved.getCarId()),
                    "Created car plate=" + saved.getLicensePlate() + " ownerId=" + userId);
            return ResponseEntity.status(HttpStatus.CREATED).body(saved);
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<car> updateCar(
            @PathVariable Integer id,
            @RequestBody car updated) {
        car existing = carDao.findById(id).orElse(null);
        if (existing == null) {
            return ResponseEntity.notFound().build();
        }
        if (!normalizeAndValidate(updated)) {
            return ResponseEntity.badRequest().build();
        }
        if (carDao.existsByLicensePlateAndCarIdNot(updated.getLicensePlate(), id)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }

        // owner and status are intentionally not changed here (status has its own endpoint)
        existing.setLicensePlate(updated.getLicensePlate());
        existing.setBrand(updated.getBrand());
        existing.setModel(updated.getModel());
        existing.setSeatCapacity(updated.getSeatCapacity());
        existing.setFuelType(updated.getFuelType());
        existing.setPricePerDay(updated.getPricePerDay());
        existing.setPricePerKm(updated.getPricePerKm());

        try {
            car saved = carDao.saveAndFlush(existing);
            auditLogger.logCurrentAdmin("UPDATE_CAR", "CAR", String.valueOf(id),
                    "Updated car plate=" + saved.getLicensePlate());
            return ResponseEntity.ok(saved);
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<car> updateCarStatus(
            @PathVariable Integer id,
            @RequestParam String status) {
        String normalizedStatus = normalize(status);
        if (!VALID_STATUSES.contains(normalizedStatus)) {
            return ResponseEntity.badRequest().build();
        }
        car existing = carDao.findById(id).orElse(null);
        if (existing == null) {
            return ResponseEntity.notFound().build();
        }
        existing.setStatus(normalizedStatus);
        car saved = carDao.save(existing);
        auditLogger.logCurrentAdmin("SET_CAR_STATUS", "CAR", String.valueOf(id),
                "Set status=" + normalizedStatus);
        return ResponseEntity.ok(saved);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCar(@PathVariable Integer id) {
        if (!carDao.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        try {
            carDao.deleteById(id);
            carDao.flush();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
        auditLogger.logCurrentAdmin("DELETE_CAR", "CAR", String.valueOf(id), "Deleted car");
        return ResponseEntity.noContent().build();
    }

    // ---- helpers ----

    private static String normalize(String value) {
        return value == null ? null : value.trim().toUpperCase();
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    /** Accepts an ISO date (yyyy-MM-dd) or an ISO local date-time (no zone / offset). */
    private static LocalDateTime parseBoundary(String value, boolean dateIsInclusive) {
        String v = value.trim();
        if (v.length() == 10) {
            LocalDate date = LocalDate.parse(v);
            return dateIsInclusive ? date.plusDays(1).atStartOfDay() : date.atStartOfDay();
        }
        return LocalDateTime.parse(v);
    }

    private static boolean isValidMoney(BigDecimal value, int maxPrecision) {
        if (value == null || value.signum() < 0) {
            return false;
        }
        return value.setScale(2, RoundingMode.HALF_UP).precision() <= maxPrecision;
    }

    /**
     * Trims/normalizes the incoming car in place and validates it.
     * Returns false if any field is missing, too long or not an allowed value.
     */
    private static boolean normalizeAndValidate(car c) {
        if (c == null
                || isBlank(c.getLicensePlate())
                || isBlank(c.getBrand())
                || isBlank(c.getModel())
                || isBlank(c.getSeatCapacity())
                || isBlank(c.getFuelType())) {
            return false;
        }

        String plate = normalize(c.getLicensePlate());
        String brand = c.getBrand().trim();
        String model = c.getModel().trim();
        String seats = normalize(c.getSeatCapacity());
        String fuel = normalize(c.getFuelType());

        if (plate.length() > 20 || brand.length() > 50 || model.length() > 50) {
            return false;
        }
        if (!VALID_SEAT_CAPACITIES.contains(seats) || !VALID_FUEL_TYPES.contains(fuel)) {
            return false;
        }
        if (!isValidMoney(c.getPricePerDay(), PRICE_PER_DAY_PRECISION)
                || !isValidMoney(c.getPricePerKm(), PRICE_PER_KM_PRECISION)) {
            return false;
        }

        c.setLicensePlate(plate);
        c.setBrand(brand);
        c.setModel(model);
        c.setSeatCapacity(seats);
        c.setFuelType(fuel);
        c.setPricePerDay(c.getPricePerDay().setScale(2, RoundingMode.HALF_UP));
        c.setPricePerKm(c.getPricePerKm().setScale(2, RoundingMode.HALF_UP));
        return true;
    }
}
