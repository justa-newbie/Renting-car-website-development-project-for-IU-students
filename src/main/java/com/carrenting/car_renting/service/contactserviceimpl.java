package com.carrenting.car_renting.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.carrenting.car_renting.dao.contactdao;
import com.carrenting.car_renting.model.contactmessage;

@Service
public class contactserviceimpl implements contactservice {

    private final contactdao contactDao;

    public contactserviceimpl(contactdao contactDao) {
        this.contactDao = contactDao;
    }

    @Override
    @Transactional
    public void submit(String name, String email, String subject, String message) {
        contactmessage created = new contactmessage();
        created.setName(name);
        created.setEmail(email);
        created.setSubject(subject == null || subject.isEmpty() ? null : subject);
        created.setMessage(message);
        contactDao.save(created);
    }
}
