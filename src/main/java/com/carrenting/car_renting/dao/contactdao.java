package com.carrenting.car_renting.dao;

import com.carrenting.car_renting.model.contactmessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface contactdao extends JpaRepository<contactmessage, Integer> {
}
