package com.carrenting.car_renting.dao;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.carrenting.car_renting.model.booking;

import jakarta.persistence.LockModeType;

@Repository
public interface bookingdao extends JpaRepository<booking, Integer> {

    Optional<booking> findByBookingCode(String bookingCode);

    List<booking> findAllByOrderByCreatedAtDesc();

    List<booking> findByRenter_UserIdOrderByCreatedAtDesc(Integer userId);

    Page<booking> findByRenter_UserId(Integer userId, Pageable pageable);

    List<booking> findByStatusOrderByCreatedAtDesc(String status);

    Page<booking> findByStatus(String status, Pageable pageable);

    List<booking> findByCar_CarId(Integer carId);

    @Query("""
            SELECT COUNT(b) > 0 FROM booking b
            WHERE b.car.carId = :carId
              AND b.status IN ('PENDING', 'CONFIRMED', 'ONGOING')
              AND b.startDate < :endDate
              AND b.endDate > :startDate
            """)
    boolean existsOverlappingBooking(
            @Param("carId") Integer carId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    // ---- busy dates & review eligibility ----

    List<booking> findByCar_CarIdAndStatusInAndEndDateGreaterThanAndStartDateLessThanOrderByStartDateAsc(
            Integer carId,
            Collection<String> statuses,
            LocalDate windowStart,
            LocalDate windowEnd);

    List<booking> findByRenter_UserIdAndCar_CarIdAndStatusOrderByEndDateDesc(
            Integer userId,
            Integer carId,
            String status);

    // ---- driver assignment (for PATCH /api/bookings/admin/{id}/driver & DriverService) ----

    boolean existsByDriverId(Integer driverId);

    boolean existsByDriverIdAndStatusIn(Integer driverId, Collection<String> statuses);

    boolean existsByDriverIdAndStatusInAndStartDateLessThanAndEndDateGreaterThanAndBookingIdNot(
            Integer driverId,
            Collection<String> statuses,
            LocalDate requestedEnd,
            LocalDate requestedStart,
            Integer bookingId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM booking b WHERE b.bookingId = :id")
    Optional<booking> findByIdForUpdate(@Param("id") Integer id);
}
