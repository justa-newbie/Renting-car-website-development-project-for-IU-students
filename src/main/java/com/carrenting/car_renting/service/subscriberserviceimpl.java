package com.carrenting.car_renting.service;

import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.carrenting.car_renting.dao.subscriberdao;
import com.carrenting.car_renting.model.subscriber;

@Service
public class subscriberserviceimpl implements subscriberservice {

    private final subscriberdao subscriberDao;

    public subscriberserviceimpl(subscriberdao subscriberDao) {
        this.subscriberDao = subscriberDao;
    }

    // Deliberately not @Transactional: a failed insert must not poison an outer transaction
    @Override
    public boolean subscribe(String email) {
        String mail = email.toLowerCase(Locale.ROOT);
        if (subscriberDao.existsByEmail(mail)) {
            return false;
        }
        subscriber created = new subscriber();
        created.setEmail(mail);
        try {
            subscriberDao.saveAndFlush(created);
            return true;
        } catch (DataIntegrityViolationException ex) {
            if (subscriberDao.existsByEmail(mail)) {
                return false;
            }
            throw ex;
        }
    }
}
