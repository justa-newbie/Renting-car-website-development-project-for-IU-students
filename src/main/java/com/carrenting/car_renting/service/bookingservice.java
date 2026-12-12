package com.carrenting.car_renting.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.carrenting.car_renting.model.booking;

public interface bookingservice {

    Page<booking> getAllBookings(Pageable pageable);

    Page<booking> getBookingsByRenter(Integer renterId, Pageable pageable);

    Page<booking> getBookingsByStatus(String status, Pageable pageable);

    booking getBookingById(Integer id);

    booking getBookingByCode(String bookingCode);

    booking createBooking(Integer renterId, Integer carId, booking bookingRequest, String discountCode);

    booking updateBookingStatus(Integer id, String status);

    booking cancelBooking(Integer id);

    void deleteBooking(Integer id);

    /** driverId null means unassign. */
    booking assignDriver(Integer bookingId, Integer driverId);
}
