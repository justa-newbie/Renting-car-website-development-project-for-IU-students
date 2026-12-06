package com.carrenting.car_renting.dao;

import com.carrenting.car_renting.model.booking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface bookingdao extends JpaRepository<booking, Integer> {
    List<booking> findAllByOrderByCreatedAtDesc();

    List<booking> findByRenter_UserIdOrderByCreatedAtDesc(Integer userId);

    List<booking> findByCar_CarId(Integer carId);

    List<booking> findByStatusOrderByCreatedAtDesc(String status);

    // Overlap: existing.start < requestedEnd AND existing.end > requestedStart
    boolean existsByCar_CarIdAndStatusInAndStartDatetimeLessThanAndEndDatetimeGreaterThan(
            Integer carId,
            Collection<String> statuses,
            LocalDateTime requestedEnd,
            LocalDateTime requestedStart);
}
