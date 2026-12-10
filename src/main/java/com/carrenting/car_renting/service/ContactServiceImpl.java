package com.carrenting.car_renting.service;

import com.carrenting.car_renting.dao.contactdao;
import com.carrenting.car_renting.model.contactmessage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContactServiceImpl implements ContactService {

    private final contactdao contactDao;

    public ContactServiceImpl(contactdao contactDao) {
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
