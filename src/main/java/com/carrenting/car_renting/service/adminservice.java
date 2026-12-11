package com.carrenting.car_renting.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.carrenting.car_renting.model.admin;

public interface adminservice {

    Page<admin> getAllAdmins(Pageable pageable);

    List<admin> getAllAdmins();

    admin getAdminById(Integer id);

    admin createAdmin(admin newAdmin);

    admin updateAdmin(Integer id, admin updated);

    void deleteAdmin(Integer id);
    
    AdminStats getStats();

    record AdminStats(
            Map<String, Long> usersByRole,
            Map<String, Long> carsByStatus,
            Map<String, Long> bookingsByStatus,
            long totalDrivers,
            long activeDrivers,
            long expiredDriverLicenses,
            BigDecimal completedRevenue) {
    }
}
