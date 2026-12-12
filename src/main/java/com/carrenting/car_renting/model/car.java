package com.carrenting.car_renting.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "cars")
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class car {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "car_id")
    private Integer carId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler", "passwordHash",
            "email", "phoneNumber", "role", "active", "emailVerified", "lastLogin", "createdAt", "updatedAt"})
    private owner owner;

    // Admin gửi kèm ownerId khi tạo xe cho chủ xe (không lưu thành cột riêng)
    @Transient
    @com.fasterxml.jackson.annotation.JsonProperty(value = "ownerId", access = com.fasterxml.jackson.annotation.JsonProperty.Access.WRITE_ONLY)
    private Integer ownerIdInput;

    public Integer getOwnerIdInput() { return ownerIdInput; }
    public void setOwnerIdInput(Integer ownerIdInput) { this.ownerIdInput = ownerIdInput; }

    @Column(nullable = false, length = 60)
    private String brand;

    @Column(nullable = false, length = 80)
    private String model;

    @Column(nullable = false)
    private Integer year;

    @Column(nullable = false)
    private Integer seats;

    @Column(nullable = false, length = 30)
    private String type;

    @Column(length = 30)
    private String color;

    @Column(nullable = false, length = 30)
    private String fuel;

    @Column(nullable = false, length = 30)
    private String transmission;

    @Column(name = "price_per_day", nullable = false, precision = 12, scale = 2)
    private BigDecimal pricePerDay;

    @Column(name = "price_per_km", precision = 10, scale = 2)
    private BigDecimal pricePerKm = BigDecimal.ZERO;

    @Column(nullable = false, length = 80)
    private String city;

    @Column(nullable = false, unique = true, length = 30)
    private String plate;

    @Column(name = "driver_only", nullable = false)
    private boolean driverOnly = false;

    @Column(name = "driver_fee", precision = 12, scale = 2)
    private BigDecimal driverFee = BigDecimal.ZERO;

    @Column(precision = 12, scale = 2)
    private BigDecimal deposit = BigDecimal.ZERO;

    @Column(name = "km_limit")
    private Integer kmLimit = 0;

    @Column(length = 255)
    private String image;

    @Column(nullable = false, length = 30)
    private String status = "ACTIVE";

    @Column(name = "is_new", nullable = false)
    private boolean isNew = false;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = "ACTIVE";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public Integer getCarId() { return carId; }
    public void setCarId(Integer carId) { this.carId = carId; }

    public owner getOwner() { return owner; }
    public void setOwner(owner owner) { this.owner = owner; }

    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }

    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }

    public Integer getYear() { return year; }
    public void setYear(Integer year) { this.year = year; }

    public Integer getSeats() { return seats; }
    public void setSeats(Integer seats) { this.seats = seats; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }

    public String getFuel() { return fuel; }
    public void setFuel(String fuel) { this.fuel = fuel; }

    public String getTransmission() { return transmission; }
    public void setTransmission(String transmission) { this.transmission = transmission; }

    public BigDecimal getPricePerDay() { return pricePerDay; }
    public void setPricePerDay(BigDecimal pricePerDay) { this.pricePerDay = pricePerDay; }

    public BigDecimal getPricePerKm() { return pricePerKm; }
    public void setPricePerKm(BigDecimal pricePerKm) { this.pricePerKm = pricePerKm; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public String getPlate() { return plate; }
    public void setPlate(String plate) { this.plate = plate; }

    public boolean isDriverOnly() { return driverOnly; }
    public void setDriverOnly(boolean driverOnly) { this.driverOnly = driverOnly; }

    public BigDecimal getDriverFee() { return driverFee; }
    public void setDriverFee(BigDecimal driverFee) { this.driverFee = driverFee; }

    public BigDecimal getDeposit() { return deposit; }
    public void setDeposit(BigDecimal deposit) { this.deposit = deposit; }

    public Integer getKmLimit() { return kmLimit; }
    public void setKmLimit(Integer kmLimit) { this.kmLimit = kmLimit; }

    public String getImage() { return image; }
    public void setImage(String image) { this.image = image; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public boolean isNew() { return isNew; }
    public void setNew(boolean aNew) { isNew = aNew; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
