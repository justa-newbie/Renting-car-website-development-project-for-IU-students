package com.carrenting.car_renting.service;

import com.carrenting.car_renting.dao.BookingDao;
import com.carrenting.car_renting.dao.CarDao;
import com.carrenting.car_renting.dao.DiscountDao;
import com.carrenting.car_renting.dao.renterdao;
import com.carrenting.car_renting.exception.ResourceNotFoundException;
import com.carrenting.car_renting.model.Booking;
import com.carrenting.car_renting.model.Car;
import com.carrenting.car_renting.model.Discount;
import com.carrenting.car_renting.model.renter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class BookingServiceImpl implements BookingService {

    private final BookingDao bookingDao;
    private final renterdao renterDao;
    private final CarDao carDao;
    private final DiscountDao discountDao;
    private final DiscountService discountService;

    public BookingServiceImpl(
            BookingDao bookingDao,
            renterdao renterDao,
            CarDao carDao,
            DiscountDao discountDao,
            DiscountService discountService) {
        this.bookingDao = bookingDao;
        this.renterDao = renterDao;
        this.carDao = carDao;
        this.discountDao = discountDao;
        this.discountService = discountService;
    }

    @Override
    public Page<Booking> getAllBookings(Pageable pageable) {
        return bookingDao.findAll(pageable);
    }

    @Override
    public Page<Booking> getBookingsByRenter(Integer renterId, Pageable pageable) {
        return bookingDao.findByRenter_UserId(renterId, pageable);
    }

    @Override
    public Page<Booking> getBookingsByStatus(String status, Pageable pageable) {
        return bookingDao.findByStatus(status, pageable);
    }

    @Override
    public Booking getBookingById(Integer id) {
        return bookingDao.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", "id", id));
    }

    @Override
    public Booking getBookingByCode(String bookingCode) {
        return bookingDao.findByBookingCode(bookingCode)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", "bookingCode", bookingCode));
    }

    @Override
    @Transactional
    public Booking createBooking(Integer renterId, Integer carId, Booking bookingRequest, String discountCode) {
        if (bookingRequest.getStartDate() == null || bookingRequest.getEndDate() == null) {
            throw new IllegalArgumentException("Start date and end date are required.");
        }
        if (bookingRequest.getEndDate().isBefore(bookingRequest.getStartDate())) {
            throw new IllegalArgumentException("End date must be on or after start date.");
        }

        renter foundRenter = renterDao.findById(renterId)
                .orElseThrow(() -> new ResourceNotFoundException("Renter", "id", renterId));
        Car foundCar = carDao.findById(carId)
                .orElseThrow(() -> new ResourceNotFoundException("Car", "id", carId));

        if (!"ACTIVE".equalsIgnoreCase(foundCar.getStatus())) {
            throw new IllegalArgumentException("Car is not available for booking.");
        }
        if (bookingDao.existsOverlappingBooking(carId, bookingRequest.getStartDate(), bookingRequest.getEndDate())) {
            throw new IllegalArgumentException("Car is already booked for the selected dates.");
        }

        long days = ChronoUnit.DAYS.between(bookingRequest.getStartDate(), bookingRequest.getEndDate()) + 1;
        BigDecimal basePrice = foundCar.getPricePerDay().multiply(BigDecimal.valueOf(days));
        BigDecimal driverCost = (bookingRequest.isWithDriver() && foundCar.getDriverFee() != null)
                ? foundCar.getDriverFee().multiply(BigDecimal.valueOf(days))
                : BigDecimal.ZERO;
        BigDecimal totalPrice = basePrice.add(driverCost);

        BigDecimal discountAmount = BigDecimal.ZERO;
        Discount appliedDiscount = null;
        if (discountCode != null && !discountCode.isBlank()) {
            discountAmount = discountService.calculateDiscountAmount(discountCode.trim(), totalPrice);
            appliedDiscount = discountService.getDiscountByCode(discountCode.trim());
            appliedDiscount.setUsedCount(appliedDiscount.getUsedCount() + 1);
            discountDao.save(appliedDiscount);
        }

        Booking booking = new Booking();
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
        booking.setStatus("PENDING");

        return bookingDao.save(booking);
    }

    @Override
    @Transactional
    public Booking updateBookingStatus(Integer id, String status) {
        Booking booking = getBookingById(id);
        booking.setStatus(status);
        return bookingDao.save(booking);
    }

    @Override
    @Transactional
    public Booking cancelBooking(Integer id) {
        Booking booking = getBookingById(id);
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
            throw new ResourceNotFoundException("Booking", "id", id);
        }
        bookingDao.deleteById(id);
    }
}
