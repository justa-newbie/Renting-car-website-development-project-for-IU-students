package com.carrenting.car_renting.service;

import com.carrenting.car_renting.model.user;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface userservice {

    Page<user> getAllUsers(Pageable pageable);

    List<user> getAllUsers();

    user getUserById(Integer id);

    user getUserByEmail(String email);

    user updateActiveStatus(Integer id, boolean active);

    void deleteUser(Integer id);
}
