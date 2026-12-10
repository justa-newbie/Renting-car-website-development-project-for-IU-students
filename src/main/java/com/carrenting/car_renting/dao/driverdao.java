package com.carrenting.car_renting.dao;

import com.carrenting.car_renting.model.driver;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface driverdao extends JpaRepository<driver, Integer> {

    boolean existsByPhoneNumber(String phoneNumber);

    boolean existsByPhoneNumberAndDriverIdNot(String phoneNumber, Integer driverId);

    boolean existsByLicenseNumber(String licenseNumber);

    boolean existsByLicenseNumberAndDriverIdNot(String licenseNumber, Integer driverId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM driver d WHERE d.driverId = :id")
    Optional<driver> findByIdForUpdate(@Param("id") Integer id);
}
