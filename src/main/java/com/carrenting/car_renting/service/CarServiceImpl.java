package com.carrenting.car_renting.service;

import com.carrenting.car_renting.dao.bookingdao;
import com.carrenting.car_renting.dao.cardao;
import com.carrenting.car_renting.exception.ResourceNotFoundException;
import com.carrenting.car_renting.model.booking;
import com.carrenting.car_renting.model.car;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class CarServiceImpl implements CarService {

    // Same statuses that block a car in bookingcontroller's overlap check; keep the two lists in sync
    private static final List<String> BLOCKING_STATUSES = List.of("PENDING", "CONFIRMED", "ONGOING");

    private final cardao carDao;
    private final bookingdao bookingDao;

    public CarServiceImpl(cardao carDao, bookingdao bookingDao) {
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
    public car getCarById(Integer id) {
        return carDao.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Car", "id", id));
    }

    @Override
    @Transactional
    public car createCar(car newCar) {
        if (carDao.existsByLicensePlate(newCar.getLicensePlate())) {
            throw new IllegalArgumentException("Plate number already exists: " + newCar.getLicensePlate());
        }
        return carDao.save(newCar);
    }

    @Override
    @Transactional
    public car updateCar(Integer id, car updated) {
        car existing = getCarById(id);
        existing.setLicensePlate(updated.getLicensePlate());
        existing.setBrand(updated.getBrand());
        existing.setModel(updated.getModel());
        existing.setSeatCapacity(updated.getSeatCapacity());
        existing.setFuelType(updated.getFuelType());
        existing.setPricePerDay(updated.getPricePerDay());
        existing.setPricePerKm(updated.getPricePerKm());
        if (updated.getStatus() != null) {
            existing.setStatus(updated.getStatus());
        }
        return carDao.save(existing);
    }

    @Override
    @Transactional
    public void deleteCar(Integer id) {
        if (!carDao.existsById(id)) {
            throw new ResourceNotFoundException("Car", "id", id);
        }
        carDao.deleteById(id);
    }

    @Override
    public List<BusyRange> getBusyRanges(Integer carId, LocalDateTime from, LocalDateTime to) {
        if (!carDao.existsById(carId)) {
            throw new ResourceNotFoundException("Car", "id", carId);
        }
        List<booking> bookings = bookingDao
                .findByCar_CarIdAndStatusInAndEndDatetimeGreaterThanAndStartDatetimeLessThanOrderByStartDatetimeAsc(
                        carId, BLOCKING_STATUSES, from, to);
        return bookings.stream()
                .map(b -> new BusyRange(b.getStartDatetime(), b.getEndDatetime()))
                .toList();
    }
}
