package com.carrenting.car_renting.dao;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.carrenting.car_renting.model.admin;

@Repository
public interface admindao extends JpaRepository<admin, Integer> {
    Optional<admin> findByEmail(String email);

    @Query(value = "SELECT role, COUNT(*) FROM users GROUP BY role", nativeQuery = true)
    List<Object[]> countUsersByRole();

    @Query(value = "SELECT status, COUNT(*) FROM cars GROUP BY status", nativeQuery = true)
    List<Object[]> countCarsByStatus();

    @Query(value = "SELECT status, COUNT(*) FROM bookings GROUP BY status", nativeQuery = true)
    List<Object[]> countBookingsByStatus();

    @Query(value = "SELECT COUNT(*) FROM drivers", nativeQuery = true)
    long countDrivers();

    @Query(value = "SELECT COUNT(*) FROM drivers WHERE is_active = TRUE", nativeQuery = true)
    long countActiveDrivers();

    @Query(value = "SELECT COUNT(*) FROM drivers WHERE license_expiry_date < CURRENT_DATE", nativeQuery = true)
    long countExpiredDriverLicenses();

    @Query(value = "SELECT COALESCE(SUM(total_price), 0) FROM bookings WHERE status = 'COMPLETED'", nativeQuery = true)
    BigDecimal sumCompletedRevenue();
}
