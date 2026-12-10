package com.carrenting.car_renting.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "bookings")
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "booking_id")
    private Integer bookingId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "renter_id", nullable = false)
    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler", "driverLicense", "passwordHash",
            "email", "phoneNumber", "role", "active", "emailVerified", "lastLogin", "createdAt", "updatedAt"})
    private renter renter;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "car_id", nullable = false)
    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler", "owner", "createdAt", "updatedAt"})
    private car car;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "discount_id")
    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
    private discount discount;

    @Column(name = "driver_id")
    private Integer driverId;

    @Column(name = "purpose", nullable = false, length = 20)
    private String purpose;

    @Column(name = "purpose_note", length = 255)
    private String purposeNote;

    @Column(name = "pricing_mode", nullable = false, length = 30)
    private String pricingMode;

    @Column(name = "start_datetime", nullable = false)
    private LocalDateTime startDatetime;

    @Column(name = "end_datetime", nullable = false)
    private LocalDateTime endDatetime;

    @Column(name = "estimated_km", precision = 10, scale = 2)
    private BigDecimal estimatedKm;

    @Column(name = "km_included", precision = 10, scale = 2)
    private BigDecimal kmIncluded;

    @Column(name = "price_per_km", precision = 10, scale = 2)
    private BigDecimal pricePerKm;

    @Column(name = "actual_km", precision = 10, scale = 2)
    private BigDecimal actualKm;

    @Column(name = "extra_km", nullable = false, precision = 10, scale = 2)
    private BigDecimal extraKm = BigDecimal.ZERO;

    @Column(name = "km_fee", nullable = false, precision = 12, scale = 2)
    private BigDecimal kmFee = BigDecimal.ZERO;

    @Column(name = "base_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal basePrice;

    @Column(name = "discount_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(name = "total_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalPrice;

    @Column(name = "terms_accepted", nullable = false)
    private boolean termsAccepted = false;

    @Column(name = "status", nullable = false, length = 20)
    private String status = "PENDING";

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public Integer getBookingId() { return bookingId; }
    public void setBookingId(Integer bookingId) { this.bookingId = bookingId; }

    public renter getRenter() { return renter; }
    public void setRenter(renter renter) { this.renter = renter; }

    public car getCar() { return car; }
    public void setCar(car car) { this.car = car; }

    public discount getDiscount() { return discount; }
    public void setDiscount(discount discount) { this.discount = discount; }

    public Integer getDriverId() { return driverId; }
    public void setDriverId(Integer driverId) { this.driverId = driverId; }

    public String getPurpose() { return purpose; }
    public void setPurpose(String purpose) { this.purpose = purpose; }

    public String getPurposeNote() { return purposeNote; }
    public void setPurposeNote(String purposeNote) { this.purposeNote = purposeNote; }

    public String getPricingMode() { return pricingMode; }
    public void setPricingMode(String pricingMode) { this.pricingMode = pricingMode; }

    public LocalDateTime getStartDatetime() { return startDatetime; }
    public void setStartDatetime(LocalDateTime startDatetime) { this.startDatetime = startDatetime; }

    public LocalDateTime getEndDatetime() { return endDatetime; }
    public void setEndDatetime(LocalDateTime endDatetime) { this.endDatetime = endDatetime; }

    public BigDecimal getEstimatedKm() { return estimatedKm; }
    public void setEstimatedKm(BigDecimal estimatedKm) { this.estimatedKm = estimatedKm; }

    public BigDecimal getKmIncluded() { return kmIncluded; }
    public void setKmIncluded(BigDecimal kmIncluded) { this.kmIncluded = kmIncluded; }

    public BigDecimal getPricePerKm() { return pricePerKm; }
    public void setPricePerKm(BigDecimal pricePerKm) { this.pricePerKm = pricePerKm; }

    public BigDecimal getActualKm() { return actualKm; }
    public void setActualKm(BigDecimal actualKm) { this.actualKm = actualKm; }

    public BigDecimal getExtraKm() { return extraKm; }
    public void setExtraKm(BigDecimal extraKm) { this.extraKm = extraKm; }

    public BigDecimal getKmFee() { return kmFee; }
    public void setKmFee(BigDecimal kmFee) { this.kmFee = kmFee; }

    public BigDecimal getBasePrice() { return basePrice; }
    public void setBasePrice(BigDecimal basePrice) { this.basePrice = basePrice; }

    public BigDecimal getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = discountAmount; }

    public BigDecimal getTotalPrice() { return totalPrice; }
    public void setTotalPrice(BigDecimal totalPrice) { this.totalPrice = totalPrice; }

    public boolean isTermsAccepted() { return termsAccepted; }
    public void setTermsAccepted(boolean termsAccepted) { this.termsAccepted = termsAccepted; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
