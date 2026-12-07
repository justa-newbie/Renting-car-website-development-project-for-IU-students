package com.carrenting.car_renting.service;

import com.carrenting.car_renting.model.driverlicense;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface DriverLicenseService {

    Page<driverlicense> getAllLicenses(Pageable pageable);

    List<driverlicense> getAllLicenses();

    driverlicense getLicenseById(Integer id);

    driverlicense getLicenseByRenterId(Integer userId);

    List<driverlicense> getLicensesByStatus(String status);

    driverlicense createLicenseForRenter(Integer userId, driverlicense license);

    driverlicense verifyLicense(Integer id, String status, Integer adminId);

    void deleteLicense(Integer id);
}
