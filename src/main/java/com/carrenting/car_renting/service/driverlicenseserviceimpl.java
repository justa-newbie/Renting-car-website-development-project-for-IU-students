package com.carrenting.car_renting.service;

import com.carrenting.car_renting.dao.admindao;
import com.carrenting.car_renting.dao.driverlicensedao;
import com.carrenting.car_renting.dao.renterdao;
import com.carrenting.car_renting.exception.resourcenotfoundexception;
import com.carrenting.car_renting.model.admin;
import com.carrenting.car_renting.model.driverlicense;
import com.carrenting.car_renting.model.renter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class driverlicenseserviceimpl implements driverlicenseservice {

    private final driverlicensedao licenseDao;
    private final renterdao renterDao;
    private final admindao adminDao;

    public driverlicenseserviceimpl(driverlicensedao licenseDao, renterdao renterDao, admindao adminDao) {
        this.licenseDao = licenseDao;
        this.renterDao = renterDao;
        this.adminDao = adminDao;
    }

    @Override
    public Page<driverlicense> getAllLicenses(Pageable pageable) {
        return licenseDao.findAll(pageable);
    }

    @Override
    public List<driverlicense> getAllLicenses() {
        return licenseDao.findAll();
    }

    @Override
    public driverlicense getLicenseById(Integer id) {
        return licenseDao.findById(id)
                .orElseThrow(() -> new resourcenotfoundexception("DriverLicense", "id", id));
    }

    @Override
    public driverlicense getLicenseByRenterId(Integer userId) {
        return licenseDao.findByRenter_UserId(userId)
                .orElseThrow(() -> new resourcenotfoundexception("DriverLicense", "renterId", userId));
    }

    @Override
    public List<driverlicense> getLicensesByStatus(String status) {
        return licenseDao.findByVerificationStatus(status);
    }

    @Override
    @Transactional
    public driverlicense createLicenseForRenter(Integer userId, driverlicense license) {
        renter foundRenter = renterDao.findById(userId)
                .orElseThrow(() -> new resourcenotfoundexception("Renter", "id", userId));
        if (licenseDao.existsByLicenseNumber(license.getLicenseNumber())) {
            throw new IllegalArgumentException("License number already exists: " + license.getLicenseNumber());
        }
        license.setRenter(foundRenter);
        return licenseDao.save(license);
    }

    @Override
    @Transactional
    public driverlicense verifyLicense(Integer id, String status, Integer adminId) {
        driverlicense license = getLicenseById(id);
        if (adminId != null) {
            admin verifier = adminDao.findById(adminId)
                    .orElseThrow(() -> new resourcenotfoundexception("Admin", "id", adminId));
            license.setVerifiedBy(verifier);
        }
        license.setVerificationStatus(status);
        return licenseDao.save(license);
    }

    @Override
    @Transactional
    public void deleteLicense(Integer id) {
        if (!licenseDao.existsById(id)) {
            throw new resourcenotfoundexception("DriverLicense", "id", id);
        }
        licenseDao.deleteById(id);
    }
}
