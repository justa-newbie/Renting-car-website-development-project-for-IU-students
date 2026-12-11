package com.carrenting.car_renting.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.carrenting.car_renting.model.driver;

public interface driverservice {

    List<driver> getAllDrivers();

    driver getDriverById(Integer id);

    driver createDriver(DriverInput input);

    driver updateDriver(Integer id, DriverInput input);

    void deleteDriver(Integer id);

    /** active may be null: true on create, unchanged on update. */
    record DriverInput(String fullName, String phoneNumber, String licenseNumber, String licenseClass,
                       LocalDate licenseExpiryDate, BigDecimal feePerDay, Boolean active) {
    }

    class DriverConflictException extends RuntimeException {
        public DriverConflictException(String message) {
            super(message);
        }
    }
}
