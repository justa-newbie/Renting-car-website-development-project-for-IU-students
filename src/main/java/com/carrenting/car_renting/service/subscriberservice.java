package com.carrenting.car_renting.service;

public interface subscriberservice {

    /** Returns false if the email was already subscribed. */
    boolean subscribe(String email);
}
