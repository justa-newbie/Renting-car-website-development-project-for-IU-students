package com.carrenting.car_renting.dao;

import com.carrenting.car_renting.model.subscriber;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface subscriberdao extends JpaRepository<subscriber, Integer> {
    boolean existsByEmail(String email);
}
