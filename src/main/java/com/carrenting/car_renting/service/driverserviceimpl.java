package com.carrenting.car_renting.service;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.carrenting.car_renting.dao.bookingdao;
import com.carrenting.car_renting.dao.driverdao;
import com.carrenting.car_renting.exception.resourcenotfoundexception;
import com.carrenting.car_renting.model.driver;

@Service
@Transactional(readOnly = true)
public class driverserviceimpl implements driverservice {

    private final driverdao driverDao;
    private final bookingdao bookingDao;

    public driverserviceimpl(driverdao driverDao, bookingdao bookingDao) {
        this.driverDao = driverDao;
        this.bookingDao = bookingDao;
    }

    @Override
    public List<driver> getAllDrivers() {
        return driverDao.findAll(Sort.by("driverId"));
    }

    @Override
    public driver getDriverById(Integer id) {
        return driverDao.findById(id)
                .orElseThrow(() -> new resourcenotfoundexception("Driver", "id", id));
    }

    @Override
    @Transactional
    public driver createDriver(DriverInput input) {
        if (driverDao.existsByPhoneNumber(input.phoneNumber())) {
            throw new DriverConflictException("Phone number is already registered.");
        }
        if (driverDao.existsByLicenseNumber(input.licenseNumber())) {
            throw new DriverConflictException("License number is already registered.");
        }
        return save(new driver(), input);
    }

    @Override
    @Transactional
    public driver updateDriver(Integer id, DriverInput input) {
        driver existing = driverDao.findByIdForUpdate(id)
                .orElseThrow(() -> new resourcenotfoundexception("Driver", "id", id));
        if (driverDao.existsByPhoneNumberAndDriverIdNot(input.phoneNumber(), id)) {
            throw new DriverConflictException("Phone number is already registered.");
        }
        if (driverDao.existsByLicenseNumberAndDriverIdNot(input.licenseNumber(), id)) {
            throw new DriverConflictException("License number is already registered.");
        }
        if (Boolean.FALSE.equals(input.active())
                && bookingDao.existsByDriverIdAndStatusIn(id, List.of("PENDING", "CONFIRMED", "ONGOING"))) {
            throw new DriverConflictException("Driver has open bookings. Reassign them before deactivating.");
        }
        return save(existing, input);
    }

    @Override
    @Transactional
    public void deleteDriver(Integer id) {
        driver existing = getDriverById(id);
        if (bookingDao.existsByDriverId(id)) {
            throw new DriverConflictException("Driver is linked to bookings. Deactivate instead of deleting.");
        }
        try {
            driverDao.delete(existing);
            driverDao.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new DriverConflictException("Driver is linked to bookings. Deactivate instead of deleting.");
        }
    }

    private driver save(driver target, DriverInput input) {
        target.setFullName(input.fullName());
        target.setPhoneNumber(input.phoneNumber());
        target.setLicenseNumber(input.licenseNumber());
        target.setLicenseClass(input.licenseClass());
        target.setLicenseExpiryDate(input.licenseExpiryDate());
        target.setFeePerDay(input.feePerDay());
        if (input.active() != null) {
            target.setActive(input.active());
        }
        try {
            return driverDao.saveAndFlush(target);
        } catch (DataIntegrityViolationException ex) {
            throw new DriverConflictException("Phone number or license number is already registered.");
        }
    }
}
