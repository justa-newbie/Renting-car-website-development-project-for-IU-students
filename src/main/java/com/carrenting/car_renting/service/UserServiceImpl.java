package com.carrenting.car_renting.service;

import com.carrenting.car_renting.dao.userdao;
import com.carrenting.car_renting.exception.ResourceNotFoundException;
import com.carrenting.car_renting.model.user;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class UserServiceImpl implements UserService {

    private final userdao userDao;

    public UserServiceImpl(userdao userDao) {
        this.userDao = userDao;
    }

    @Override
    public Page<user> getAllUsers(Pageable pageable) {
        return userDao.findAll(pageable);
    }

    @Override
    public List<user> getAllUsers() {
        return userDao.findAll();
    }

    @Override
    public user getUserById(Integer id) {
        return userDao.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));
    }

    @Override
    public user getUserByEmail(String email) {
        return userDao.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    @Override
    @Transactional
    public user updateActiveStatus(Integer id, boolean active) {
        user existing = getUserById(id);
        existing.setActive(active);
        return userDao.save(existing);
    }

    @Override
    @Transactional
    public void deleteUser(Integer id) {
        if (!userDao.existsById(id)) {
            throw new ResourceNotFoundException("User", "id", id);
        }
        userDao.deleteById(id);
    }
}
