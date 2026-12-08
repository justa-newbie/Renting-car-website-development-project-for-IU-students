package com.carrenting.car_renting.dao;

import com.carrenting.car_renting.model.Booking;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface BookingDao extends JpaRepository<Booking, Integer> {

    Optional<Booking> findByBookingCode(String bookingCode);

    Page<Booking> findByRenter_UserId(Integer userId, Pageable pageable);

    Page<Booking> findByStatus(String status, Pageable pageable);

    List<Booking> findByCar_CarId(Integer carId);

    @Query("""
            SELECT COUNT(b) > 0 FROM Booking b
            WHERE b.car.carId = :carId
              AND b.status IN ('PENDING', 'CONFIRMED', 'ONGOING')
              AND b.startDate < :endDate
              AND b.endDate > :startDate
            """)
    boolean existsOverlappingBooking(
            @Param("carId") Integer carId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);
}
