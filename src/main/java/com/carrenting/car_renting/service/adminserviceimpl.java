package com.carrenting.car_renting.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.carrenting.car_renting.dao.admindao;
import com.carrenting.car_renting.dao.userdao;
import com.carrenting.car_renting.exception.resourcenotfoundexception;
import com.carrenting.car_renting.model.admin;

@Service
@Transactional(readOnly = true)
public class adminserviceimpl implements adminservice {

    private final admindao adminDao;
    private final userdao userDao;
    private final PasswordEncoder passwordEncoder;

    public adminserviceimpl(admindao adminDao, userdao userDao, PasswordEncoder passwordEncoder) {
        this.adminDao = adminDao;
        this.userDao = userDao;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public Page<admin> getAllAdmins(Pageable pageable) {
        return adminDao.findAll(pageable);
    }

    @Override
    public List<admin> getAllAdmins() {
        return adminDao.findAll();
    }

    @Override
    public admin getAdminById(Integer id) {
        return adminDao.findById(id)
                .orElseThrow(() -> new resourcenotfoundexception("Admin", "id", id));
    }

    @Override
    @Transactional
    public admin createAdmin(admin newAdmin) {
        if (userDao.existsByEmail(newAdmin.getEmail())) {
            throw new IllegalArgumentException("Email is already registered: " + newAdmin.getEmail());
        }
        if (userDao.existsByPhoneNumber(newAdmin.getPhoneNumber())) {
            throw new IllegalArgumentException("Phone number is already registered: " + newAdmin.getPhoneNumber());
        }
        newAdmin.setPasswordHash(passwordEncoder.encode(newAdmin.getPasswordHash()));
        return adminDao.save(newAdmin);
    }

    @Override
    @Transactional
    public admin updateAdmin(Integer id, admin updated) {
        admin existing = getAdminById(id);
        existing.setFullName(updated.getFullName());
        existing.setEmail(updated.getEmail());
        existing.setPhoneNumber(updated.getPhoneNumber());
        existing.setActive(updated.isActive());
        return adminDao.save(existing);
    }

    @Override
    @Transactional
    public void deleteAdmin(Integer id) {
        if (!adminDao.existsById(id)) {
            throw new resourcenotfoundexception("Admin", "id", id);
        }
        adminDao.deleteById(id);
    }

    @Override
    public AdminStats getStats() {
        return new AdminStats(
                toMap(adminDao.countUsersByRole(), "ADMIN", "RENTER", "OWNER"),
                toMap(adminDao.countCarsByStatus(), "AVAILABLE", "RENTED", "MAINTENANCE", "INACTIVE"),
                toMap(adminDao.countBookingsByStatus(),
                        "PENDING", "CONFIRMED", "ONGOING", "COMPLETED", "CANCELLED"),
                adminDao.countDrivers(),
                adminDao.countActiveDrivers(),
                adminDao.countExpiredDriverLicenses(),
                adminDao.sumCompletedRevenue());
    }

    /** Every key is present, with 0 when there are no rows. */
    private static Map<String, Long> toMap(List<Object[]> rows, String... keys) {
        Map<String, Long> result = new LinkedHashMap<>();
        for (String key : keys) {
            result.put(key, 0L);
        }
        for (Object[] row : rows) {
            result.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
        }
        return result;
    }
}
