package com.carrenting.car_renting.service;

import com.carrenting.car_renting.dao.cardao;
import com.carrenting.car_renting.exception.resourcenotfoundexception;
import com.carrenting.car_renting.model.car;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@Transactional(readOnly = true)
public class carserviceimpl implements carservice {

    private final cardao carDao;

    public carserviceimpl(cardao carDao) {
        this.carDao = carDao;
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
