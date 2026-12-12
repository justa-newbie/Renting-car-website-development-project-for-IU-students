package com.carrenting.car_renting.service;

import com.carrenting.car_renting.dao.bookingdao;
import com.carrenting.car_renting.dao.cardao;
import com.carrenting.car_renting.exception.resourcenotfoundexception;
import com.carrenting.car_renting.model.booking;
import com.carrenting.car_renting.model.car;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class carserviceimpl implements carservice {

    // Same statuses that block a car in bookingcontroller's overlap check; keep the two lists in sync
    private static final List<String> BLOCKING_STATUSES = List.of("PENDING", "CONFIRMED", "ONGOING");

    private final cardao carDao;
    private final bookingdao bookingDao;

    public carserviceimpl(cardao carDao, bookingdao bookingDao) {
        this.carDao = carDao;
        this.bookingDao = bookingDao;
    }

    @Override
    public Page<car> getAllCars(Pageable pageable) {
        return carDao.findAll(pageable);
    }

    @Override
    public Page<car> getCarsByStatus(String status, Pageable pageable) {
        return carDao.findByStatus(status, pageable);
    }

    @Override
    public Page<car> getCarsByCity(String city, Pageable pageable) {
        return carDao.findByCityIgnoreCase(city, pageable);
    }

    @Override
    public Page<car> getCarsByType(String type, Pageable pageable) {
        return carDao.findByTypeIgnoreCase(type, pageable);
    }

    @Override
    public car getCarById(Integer id) {
        return carDao.findById(id)
                .orElseThrow(() -> new resourcenotfoundexception("Car", "id", id));
    }

    @Override
    @Transactional
    public car createCar(car car) {
        validateCarPricing(car);
        if (carDao.existsByPlate(car.getPlate())) {
            throw new IllegalArgumentException("Plate number already exists: " + car.getPlate());
        }
        return carDao.save(car);
    }

    @Override
    @Transactional
    public car updateCar(Integer id, car updated) {
        validateCarPricing(updated);
        car existing = getCarById(id);
        existing.setBrand(updated.getBrand());
        existing.setModel(updated.getModel());
        existing.setYear(updated.getYear());
        existing.setSeats(updated.getSeats());
        existing.setType(updated.getType());
        existing.setColor(updated.getColor());
        existing.setFuel(updated.getFuel());
        existing.setTransmission(updated.getTransmission());
        existing.setPricePerDay(updated.getPricePerDay());
        existing.setCity(updated.getCity());
        existing.setPlate(updated.getPlate());
        existing.setDriverOnly(updated.isDriverOnly());
        existing.setDriverFee(updated.getDriverFee());
        existing.setDeposit(updated.getDeposit());
        existing.setKmLimit(updated.getKmLimit());
        existing.setPricePerKm(updated.getPricePerKm());
        existing.setImage(updated.getImage());
        existing.setStatus(updated.getStatus());
        existing.setNew(updated.isNew());
        return carDao.save(existing);
    }

    @Override
    @Transactional
    public void deleteCar(Integer id) {
        if (!carDao.existsById(id)) {
            throw new resourcenotfoundexception("Car", "id", id);
        }
        carDao.deleteById(id);
    }

    @Override
    public List<BusyRange> getBusyRanges(Integer carId, LocalDateTime from, LocalDateTime to) {
        if (!carDao.existsById(carId)) {
            throw new resourcenotfoundexception("Car", "id", carId);
        }
        // Bookings are stored as dates: if "to" is after midnight, its whole day is part of the window
        LocalDate windowEnd = to.toLocalTime().equals(LocalTime.MIDNIGHT)
                ? to.toLocalDate()
                : to.toLocalDate().plusDays(1);
        List<booking> bookings = bookingDao
                .findByCar_CarIdAndStatusInAndEndDateGreaterThanAndStartDateLessThanOrderByStartDateAsc(
                        carId, BLOCKING_STATUSES, from.toLocalDate(), windowEnd);
        return bookings.stream()
                .map(b -> new BusyRange(b.getStartDate().atStartOfDay(), b.getEndDate().atStartOfDay()))
                .toList();
    }

    private void validateCarPricing(car car) {
        if (car.getPricePerDay() == null || car.getPricePerDay().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Price per day must be greater than 0.");
        }
        if (car.getDriverFee() != null && car.getDriverFee().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Driver fee cannot be negative.");
        }
        if (car.getDeposit() != null && car.getDeposit().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Deposit cannot be negative.");
        }
        if (car.getKmLimit() != null && car.getKmLimit() < 0) {
            throw new IllegalArgumentException("Km limit cannot be negative.");
        }
    }
}
