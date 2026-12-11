package com.carrenting.car_renting.dao;

import com.carrenting.car_renting.model.review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface reviewdao extends JpaRepository<review, Integer> {

    // booking and renter are fetched in the same query, so building the reviewer name causes no N+1
    @EntityGraph(attributePaths = {"booking", "booking.renter"})
    Page<review> findByBooking_Car_CarId(Integer carId, Pageable pageable);

    boolean existsByBooking_BookingId(Integer bookingId);
}
