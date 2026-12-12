package com.carrenting.car_renting.service;

import com.carrenting.car_renting.dao.renterdao;
import com.carrenting.car_renting.dao.userdao;
import com.carrenting.car_renting.exception.resourcenotfoundexception;
import com.carrenting.car_renting.model.renter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class renterserviceimpl implements renterservice {

    private final renterdao renterDao;
    private final userdao userDao;
    private final PasswordEncoder passwordEncoder;

    public renterserviceimpl(renterdao renterDao, userdao userDao, PasswordEncoder passwordEncoder) {
        this.renterDao = renterDao;
        this.userDao = userDao;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public Page<renter> getAllRenters(Pageable pageable) {
        return renterDao.findAll(pageable);
    }

    @Override
    public List<renter> getAllRenters() {
        return renterDao.findAll();
    }

    @Override
    public renter getRenterById(Integer id) {
        return renterDao.findById(id)
                .orElseThrow(() -> new resourcenotfoundexception("Renter", "id", id));
    }

    @Override
    @Transactional
    public renter createRenter(renter newRenter) {
        if (userDao.existsByEmail(newRenter.getEmail())) {
            throw new IllegalArgumentException("Email is already registered: " + newRenter.getEmail());
        }
        if (userDao.existsByPhoneNumber(newRenter.getPhoneNumber())) {
            throw new IllegalArgumentException("Phone number is already registered: " + newRenter.getPhoneNumber());
        }
        newRenter.setPasswordHash(passwordEncoder.encode(newRenter.getPasswordHash()));
        return renterDao.save(newRenter);
    }

    @Override
    @Transactional
    public renter updateRenter(Integer id, renter updated) {
        renter existing = getRenterById(id);
        existing.setFullName(updated.getFullName());
        existing.setEmail(updated.getEmail());
        existing.setPhoneNumber(updated.getPhoneNumber());
        existing.setActive(updated.isActive());
        return renterDao.save(existing);
    }

    @Override
    @Transactional
    public void deleteRenter(Integer id) {
        if (!renterDao.existsById(id)) {
            throw new resourcenotfoundexception("Renter", "id", id);
        }
        renterDao.deleteById(id);
    }
}
