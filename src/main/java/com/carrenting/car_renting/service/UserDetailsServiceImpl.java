package com.carrenting.car_renting.service;

import com.carrenting.car_renting.dao.userdao;
import com.carrenting.car_renting.model.admin;
import com.carrenting.car_renting.model.user;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserDetailsServiceImpl implements UserDetailsService {

    private final userdao userDao;

    public UserDetailsServiceImpl(userdao userDao) {
        this.userDao = userDao;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        user foundUser = userDao.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with email: " + email));

        String roleName = (foundUser instanceof admin) ? "ROLE_ADMIN" : "ROLE_USER";

        return User.builder()
                .username(foundUser.getEmail())
                .password(foundUser.getPasswordHash())
                .disabled(!foundUser.isActive())
                .authorities(List.of(new SimpleGrantedAuthority(roleName)))
                .build();
    }
}
