package com.carrenting.car_renting.service;

import com.carrenting.car_renting.dao.CarDao;
import com.carrenting.car_renting.exception.ResourceNotFoundException;
import com.carrenting.car_renting.model.Car;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@Transactional(readOnly = true)
public class CarServiceImpl implements CarService {

    private final CarDao carDao;

    public CarServiceImpl(CarDao carDao) {
        this.carDao = carDao;
    }

    @Override
    public Page<Car> getAllCars(Pageable pageable) {
        return carDao.findAll(pageable);
    }

    @Override
    public Page<Car> getCarsByStatus(String status, Pageable pageable) {
        return carDao.findByStatus(status, pageable);
    }

    @Override
    public Page<Car> getCarsByCity(String city, Pageable pageable) {
        return carDao.findByCityIgnoreCase(city, pageable);
    }

    @Override
    public Page<Car> getCarsByType(String type, Pageable pageable) {
        return carDao.findByTypeIgnoreCase(type, pageable);
    }

    @Override
    public Car getCarById(Integer id) {
        return carDao.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Car", "id", id));
    }

    @Override
    @Transactional
    public Car createCar(Car car) {
        validateCarPricing(car);
        if (carDao.existsByPlate(car.getPlate())) {
            throw new IllegalArgumentException("Plate number already exists: " + car.getPlate());
        }
        return carDao.save(car);
    }

    @Override
    @Transactional
    public Car updateCar(Integer id, Car updated) {
        validateCarPricing(updated);
        Car existing = getCarById(id);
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
            throw new ResourceNotFoundException("Car", "id", id);
        }
        carDao.deleteById(id);
    }

    private void validateCarPricing(Car car) {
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
