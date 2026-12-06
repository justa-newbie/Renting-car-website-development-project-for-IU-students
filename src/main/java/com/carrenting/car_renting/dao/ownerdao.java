package com.carrenting.car_renting.dao;

import com.carrenting.car_renting.model.owner;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ownerdao extends JpaRepository<owner, Integer> {
    Optional<owner> findByEmail(String email);

    Optional<owner> findByPhoneNumber(String phoneNumber);

    List<owner> findByIsActive(boolean isActive);

    boolean existsByEmail(String email);

    boolean existsByPhoneNumber(String phoneNumber);

    boolean existsByEmailAndUserIdNot(String email, Integer userId);

    boolean existsByPhoneNumberAndUserIdNot(String phoneNumber, Integer userId);
}
