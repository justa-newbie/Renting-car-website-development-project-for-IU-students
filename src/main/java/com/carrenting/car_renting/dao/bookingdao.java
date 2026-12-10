package com.carrenting.car_renting.dao;

import com.carrenting.car_renting.model.booking;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface bookingdao extends JpaRepository<booking, Integer> {

    List<booking> findAllByOrderByCreatedAtDesc();

    List<booking> findByRenter_UserIdOrderByCreatedAtDesc(Integer userId);

    Page<booking> findByRenter_UserId(Integer userId, Pageable pageable);

    List<booking> findByStatusOrderByCreatedAtDesc(String status);

    Page<booking> findByStatus(String status, Pageable pageable);

    List<booking> findByCar_CarId(Integer carId);

    // ---- overlap checks (two variants exist in the repo; keep whichever bookingcontroller uses) ----

    // Derived variant: existing.start < requestedEnd AND existing.end > requestedStart
    boolean existsByCar_CarIdAndStatusInAndStartDatetimeLessThanAndEndDatetimeGreaterThan(
            Integer carId,
            Collection<String> statuses,
            LocalDateTime requestedEnd,
            LocalDateTime requestedStart);

    @Query("""
            SELECT COUNT(b) > 0 FROM booking b
            WHERE b.car.carId = :carId
              AND b.status IN :statuses
              AND b.startDatetime < :requestedEnd
              AND b.endDatetime > :requestedStart
            """)
    boolean existsOverlappingBooking(
            @Param("carId") Integer carId,
            @Param("statuses") Collection<String> statuses,
            @Param("requestedStart") LocalDateTime requestedStart,
            @Param("requestedEnd") LocalDateTime requestedEnd);

    // ---- new: busy dates for GET /api/cars/{id}/busy-dates ----

    // Bookings of a car in the given statuses that intersect the window [windowStart, windowEnd)
    List<booking> findByCar_CarIdAndStatusInAndEndDatetimeGreaterThanAndStartDatetimeLessThanOrderByStartDatetimeAsc(
            Integer carId,
            Collection<String> statuses,
            LocalDateTime windowStart,
            LocalDateTime windowEnd);

    // ---- new: review eligibility for POST /api/cars/{id}/reviews ----

    List<booking> findByRenter_UserIdAndCar_CarIdAndStatusOrderByEndDatetimeDesc(
            Integer userId,
            Integer carId,
            String status);

    // ---- driver assignment ----

    boolean existsByDriverId(Integer driverId);

    boolean existsByDriverIdAndStatusIn(Integer driverId, Collection<String> statuses);

    boolean existsByDriverIdAndStatusInAndStartDatetimeLessThanAndEndDatetimeGreaterThanAndBookingIdNot(
            Integer driverId,
            Collection<String> statuses,
            LocalDateTime requestedEnd,
            LocalDateTime requestedStart,
            Integer bookingId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM booking b WHERE b.bookingId = :id")
    Optional<booking> findByIdForUpdate(@Param("id") Integer id);
}
