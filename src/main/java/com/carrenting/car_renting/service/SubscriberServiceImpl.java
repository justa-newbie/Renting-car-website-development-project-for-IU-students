package com.carrenting.car_renting.service;

import com.carrenting.car_renting.dao.subscriberdao;
import com.carrenting.car_renting.model.subscriber;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class SubscriberServiceImpl implements SubscriberService {

    private final subscriberdao subscriberDao;

    public SubscriberServiceImpl(subscriberdao subscriberDao) {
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
                return false; // lost a race with the same email
            }
            throw ex;
        }
    }
}
