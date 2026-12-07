package com.carrenting.car_renting.service;

import com.carrenting.car_renting.model.renter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface renterservice {

    Page<renter> getAllRenters(Pageable pageable);

    List<renter> getAllRenters();

    renter getRenterById(Integer id);

    renter createRenter(renter newRenter);

    renter updateRenter(Integer id, renter updated);

    void deleteRenter(Integer id);
}
