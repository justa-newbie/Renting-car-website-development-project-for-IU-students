package com.carrenting.car_renting.service;

import com.carrenting.car_renting.model.admin;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface adminservice {

    Page<admin> getAllAdmins(Pageable pageable);

    List<admin> getAllAdmins();

    admin getAdminById(Integer id);

    admin createAdmin(admin newAdmin);

    admin updateAdmin(Integer id, admin updated);

    void deleteAdmin(Integer id);
}
