package com.carrenting.car_renting.service;

import com.carrenting.car_renting.dao.bookingdao;
import com.carrenting.car_renting.dao.cardao;
import com.carrenting.car_renting.dao.discountdao;
import com.carrenting.car_renting.dao.driverdao;
import com.carrenting.car_renting.dao.renterdao;
import com.carrenting.car_renting.exception.resourcenotfoundexception;
import com.carrenting.car_renting.model.booking;
import com.carrenting.car_renting.model.car;
import com.carrenting.car_renting.model.discount;
import com.carrenting.car_renting.model.driver;
import com.carrenting.car_renting.model.renter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class bookingserviceimpl implements bookingservice {

    private static final Set<String> ALLOWED_BOOKING_STATUSES = Set.of(
            "PENDING", "CONFIRMED", "ONGOING", "COMPLETED", "CANCELLED"
    );

    private static final List<String> OPEN_DRIVER_BOOKING_STATUSES = List.of(
            "PENDING", "CONFIRMED", "ONGOING"
    );

    // Schema note: class D is needed for 16-seaters
    private static final Set<String> LARGE_CAR_CLASSES = Set.of("D", "E");

    private static final Map<String, BigDecimal> EXTRA_PRICES = Map.of(
            "insurance", BigDecimal.valueOf(80_000),
            "roadside", BigDecimal.valueOf(40_000),
            "childseat", BigDecimal.valueOf(50_000),
            "wifi", BigDecimal.valueOf(40_000)
    );

    private final bookingdao bookingDao;
    private final renterdao renterDao;
    private final cardao carDao;
    private final discountdao discountDao;
    private final discountservice discountService;
    private final driverdao driverDao;

    public bookingserviceimpl(
            bookingdao bookingDao,
            renterdao renterDao,
            cardao carDao,
            discountdao discountDao,
            discountservice discountService,
            driverdao driverDao) {
        this.bookingDao = bookingDao;
        this.renterDao = renterDao;
        this.carDao = carDao;
        this.discountDao = discountDao;
        this.discountService = discountService;
        this.driverDao = driverDao;
    }

    @Override
    public Page<booking> getAllBookings(Pageable pageable) {
        return bookingDao.findAll(pageable);
    }

    @Override
    public Page<booking> getBookingsByRenter(Integer renterId, Pageable pageable) {
        return bookingDao.findByRenter_UserId(renterId, pageable);
    }

    @Override
    public Page<booking> getBookingsByStatus(String status, Pageable pageable) {
        return bookingDao.findByStatus(status, pageable);
    }

    @Override
    public booking getBookingById(Integer id) {
        return bookingDao.findById(id)
                .orElseThrow(() -> new resourcenotfoundexception("Booking", "id", id));
    }

    @Override
    public booking getBookingByCode(String bookingCode) {
        return bookingDao.findByBookingCode(bookingCode)
                .orElseThrow(() -> new resourcenotfoundexception("Booking", "bookingCode", bookingCode));
    }

    @Override
    @Transactional
    public booking createBooking(Integer renterId, Integer carId, booking bookingRequest, String discountCode) {
        if (bookingRequest.getStartDate() == null || bookingRequest.getEndDate() == null) {
            throw new IllegalArgumentException("Start date and end date are required.");
        }
        if (bookingRequest.getStartDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Start date cannot be in the past.");
        }
        if (!bookingRequest.getEndDate().isAfter(bookingRequest.getStartDate())) {
            throw new IllegalArgumentException("Return date must be after start date.");
        }

        renter foundRenter = renterDao.findById(renterId)
                .orElseThrow(() -> new resourcenotfoundexception("Renter", "id", renterId));
        car foundCar = carDao.findById(carId)
                .orElseThrow(() -> new resourcenotfoundexception("Car", "id", carId));

        if (!"ACTIVE".equalsIgnoreCase(foundCar.getStatus())) {
            throw new IllegalArgumentException("Car is not available for booking.");
        }
        if (bookingDao.existsOverlappingBooking(carId, bookingRequest.getStartDate(), bookingRequest.getEndDate())) {
            throw new IllegalArgumentException("Car is already booked for the selected dates.");
        }

        long days = ChronoUnit.DAYS.between(bookingRequest.getStartDate(), bookingRequest.getEndDate());
        BigDecimal basePrice = foundCar.getPricePerDay().multiply(BigDecimal.valueOf(days));
        BigDecimal driverCost = (bookingRequest.isWithDriver() && !foundCar.isDriverOnly() && foundCar.getDriverFee() != null)
                ? foundCar.getDriverFee().multiply(BigDecimal.valueOf(days))
                : BigDecimal.ZERO;

        List<String> validExtras = parseAndValidateExtras(bookingRequest.getExtras());
        BigDecimal extrasPerDay = validExtras.stream()
                .map(EXTRA_PRICES::get)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal extrasCost = extrasPerDay.multiply(BigDecimal.valueOf(days));

        BigDecimal totalPrice = basePrice.add(driverCost).add(extrasCost);

        BigDecimal discountAmount = BigDecimal.ZERO;
        discount appliedDiscount = null;
        if (discountCode != null && !discountCode.isBlank()) {
            discountAmount = discountService.calculateDiscountAmount(discountCode.trim(), totalPrice);
            appliedDiscount = discountService.getDiscountByCode(discountCode.trim());
            appliedDiscount.setUsedCount(appliedDiscount.getUsedCount() + 1);
            discountDao.save(appliedDiscount);
        }

        booking booking = new booking();
        booking.setBookingCode("IU" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        booking.setRenter(foundRenter);
        booking.setCar(foundCar);
        booking.setDiscount(appliedDiscount);
        booking.setStartDate(bookingRequest.getStartDate());
        booking.setEndDate(bookingRequest.getEndDate());
        booking.setWithDriver(bookingRequest.isWithDriver());
        booking.setPickupLocation(bookingRequest.getPickupLocation());
        booking.setTotalPrice(totalPrice);
        booking.setDiscountAmount(discountAmount);
        booking.setFinalPrice(totalPrice.subtract(discountAmount));
        if (bookingRequest.getPaymentMethod() != null) {
            booking.setPaymentMethod(bookingRequest.getPaymentMethod());
        }
        booking.setNote(bookingRequest.getNote());
        booking.setExtras(validExtras.isEmpty() ? null : String.join(",", validExtras));
        booking.setContactName(firstNonBlank(bookingRequest.getContactName(), foundRenter.getFullName()));
        booking.setContactPhone(firstNonBlank(bookingRequest.getContactPhone(), foundRenter.getPhoneNumber()));
        booking.setContactEmail(firstNonBlank(bookingRequest.getContactEmail(), foundRenter.getEmail()));
        String renterLicense = foundRenter.getDriverLicense() != null ? foundRenter.getDriverLicense().getLicenseNumber() : "";
        booking.setContactLicense(firstNonBlank(bookingRequest.getContactLicense(), renterLicense));
        booking.setStatus("PENDING");

        return bookingDao.save(booking);
    }

    @Override
    @Transactional
    public booking updateBookingStatus(Integer id, String status) {
        if (status == null || status.isBlank()) {
            throw new IllegalArgumentException("Booking status is required.");
        }
        String normalized = status.trim().toUpperCase();
        if (!ALLOWED_BOOKING_STATUSES.contains(normalized)) {
            throw new IllegalArgumentException("Invalid booking status: " + status);
        }
        booking booking = getBookingById(id);
        booking.setStatus(normalized);
        return bookingDao.save(booking);
    }

    @Override
    @Transactional
    public booking cancelBooking(Integer id) {
        booking booking = getBookingById(id);
        if ("COMPLETED".equalsIgnoreCase(booking.getStatus())
                || "CANCELLED".equalsIgnoreCase(booking.getStatus())) {
            throw new IllegalArgumentException("Booking cannot be cancelled in status: " + booking.getStatus());
        }
        booking.setStatus("CANCELLED");
        if ("PAID".equalsIgnoreCase(booking.getPaymentStatus())) {
            booking.setPaymentStatus("REFUNDED");
        }
        return bookingDao.save(booking);
    }

    @Override
    @Transactional
    public void deleteBooking(Integer id) {
        if (!bookingDao.existsById(id)) {
            throw new resourcenotfoundexception("Booking", "id", id);
        }
        bookingDao.deleteById(id);
    }

    // Row locks plus READ_COMMITTED stop two admins double-booking one driver
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public booking assignDriver(Integer bookingId, Integer driverId) {
        booking target = bookingDao.findByIdForUpdate(bookingId)
                .orElseThrow(() -> new resourcenotfoundexception("Booking", "id", bookingId));
        if (!OPEN_DRIVER_BOOKING_STATUSES.contains(target.getStatus())) {
            throw conflict("Cannot change the driver of a " + target.getStatus() + " booking.");
        }
        if (driverId == null) {
            if ("ONGOING".equals(target.getStatus())) {
                throw conflict("An ongoing booking can swap drivers but not remove one.");
            }
            target.setDriverId(null);
            return bookingDao.save(target);
        }

        driver chosen = driverDao.findByIdForUpdate(driverId)
                .orElseThrow(() -> new resourcenotfoundexception("Driver", "id", driverId));
        if (!chosen.isActive()) {
            throw conflict("Driver is inactive.");
        }
        if (chosen.getLicenseExpiryDate().isBefore(target.getEndDate())) {
            throw conflict("Driver's license expires before the booking ends.");
        }
        if (Integer.valueOf(16).equals(target.getCar().getSeats())
                && !LARGE_CAR_CLASSES.contains(chosen.getLicenseClass().toUpperCase(Locale.ROOT))) {
            throw conflict("Driver's license class does not cover a 16-seat car.");
        }
        if (bookingDao.existsByDriverIdAndStatusInAndStartDateLessThanAndEndDateGreaterThanAndBookingIdNot(
                driverId, OPEN_DRIVER_BOOKING_STATUSES, target.getEndDate(), target.getStartDate(), bookingId)) {
            throw conflict("Driver is already assigned to an overlapping booking.");
        }
        target.setDriverId(driverId);
        return bookingDao.save(target);
    }

    private static driverservice.DriverConflictException conflict(String message) {
        return new driverservice.DriverConflictException(message);
    }

    private List<String> parseAndValidateExtras(String rawExtras) {
        if (rawExtras == null || rawExtras.isBlank()) {
            return List.of();
        }
        Set<String> unique = new LinkedHashSet<>();
        for (String part : rawExtras.split(",")) {
            String key = part.trim().toLowerCase();
            if (key.isEmpty()) {
                continue;
            }
            if (!EXTRA_PRICES.containsKey(key)) {
                throw new IllegalArgumentException("Invalid extra service: " + part.trim());
            }
            unique.add(key);
        }
        return new ArrayList<>(unique);
    }

    private String firstNonBlank(String primary, String fallback) {
        if (primary != null && !primary.isBlank()) {
            return primary.trim();
        }
        return fallback != null ? fallback : "";
    }
}
