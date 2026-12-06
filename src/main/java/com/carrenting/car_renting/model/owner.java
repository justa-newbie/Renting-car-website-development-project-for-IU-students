package com.carrenting.car_renting.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

@Entity
@DiscriminatorValue("OWNER")
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class owner extends user {

    public owner() {
        super();
    }
}
