package com.carrenting.car_renting.service;

import com.carrenting.car_renting.model.booking;

public interface BookingService {

    /** driverId null means unassign. */
    booking assignDriver(Integer bookingId, Integer driverId);
}
