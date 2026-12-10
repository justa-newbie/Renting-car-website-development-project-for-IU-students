package com.carrenting.car_renting.service;

import com.carrenting.car_renting.dao.bookingdao;
import com.carrenting.car_renting.dao.driverdao;
import com.carrenting.car_renting.exception.ResourceNotFoundException;
import com.carrenting.car_renting.model.booking;
import com.carrenting.car_renting.model.driver;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class BookingServiceImpl implements BookingService {

    private static final List<String> OPEN_STATUSES = List.of("PENDING", "CONFIRMED", "ONGOING");
    // Schema note: class D is needed for 16-seaters
    private static final Set<String> LARGE_CAR_CLASSES = Set.of("D", "E");

    private final bookingdao bookingDao;
    private final driverdao driverDao;

    public BookingServiceImpl(bookingdao bookingDao, driverdao driverDao) {
        this.bookingDao = bookingDao;
        this.driverDao = driverDao;
    }

    // Row locks plus READ_COMMITTED stop two admins double-booking one driver
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public booking assignDriver(Integer bookingId, Integer driverId) {
        booking target = bookingDao.findByIdForUpdate(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", "id", bookingId));
        if (!OPEN_STATUSES.contains(target.getStatus())) {
            throw conflict("Cannot change the driver of a " + target.getStatus() + " booking.");
        }
        if (driverId == null) {
            if ("ONGOING".equals(target.getStatus())) {
                throw conflict("An ongoing booking can swap drivers but not remove one.");
            }
            target.setDriverId(null);
            return bookingDao.save(target);
        }

        driver chosen = driverDao.findByIdForUpdate(driverId)
                .orElseThrow(() -> new ResourceNotFoundException("Driver", "id", driverId));
        if (!chosen.isActive()) {
            throw conflict("Driver is inactive.");
        }
        if (chosen.getLicenseExpiryDate().isBefore(target.getEndDatetime().toLocalDate())) {
            throw conflict("Driver's license expires before the booking ends.");
        }
        if ("16".equals(target.getCar().getSeatCapacity())
                && !LARGE_CAR_CLASSES.contains(chosen.getLicenseClass().toUpperCase(Locale.ROOT))) {
            throw conflict("Driver's license class does not cover a 16-seat car.");
        }
        if (bookingDao.existsByDriverIdAndStatusInAndStartDatetimeLessThanAndEndDatetimeGreaterThanAndBookingIdNot(
                driverId, OPEN_STATUSES, target.getEndDatetime(), target.getStartDatetime(), bookingId)) {
            throw conflict("Driver is already assigned to an overlapping booking.");
        }
        target.setDriverId(driverId);
        return bookingDao.save(target);
    }

    private static DriverService.DriverConflictException conflict(String message) {
        return new DriverService.DriverConflictException(message);
    }
}
