package com.carrenting.car_renting.service;

import com.carrenting.car_renting.model.Booking;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface BookingService {

    Page<Booking> getAllBookings(Pageable pageable);

    Page<Booking> getBookingsByRenter(Integer renterId, Pageable pageable);

    Page<Booking> getBookingsByStatus(String status, Pageable pageable);

    Booking getBookingById(Integer id);

    Booking getBookingByCode(String bookingCode);

    Booking createBooking(Integer renterId, Integer carId, Booking bookingRequest, String discountCode);

    Booking updateBookingStatus(Integer id, String status);

    Booking cancelBooking(Integer id);

    void deleteBooking(Integer id);
}
