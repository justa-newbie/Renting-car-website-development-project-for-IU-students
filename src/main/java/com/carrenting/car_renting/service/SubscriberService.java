package com.carrenting.car_renting.service;

public interface SubscriberService {

    /** Returns false if the email was already subscribed. */
    boolean subscribe(String email);
}
