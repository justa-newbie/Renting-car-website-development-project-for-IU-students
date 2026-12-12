package com.carrenting.car_renting.controller;

import com.carrenting.car_renting.dao.bookingdao;
import com.carrenting.car_renting.dao.cardao;
import com.carrenting.car_renting.dao.ownerdao;
import com.carrenting.car_renting.filter.authfilter;
import com.carrenting.car_renting.model.booking;
import com.carrenting.car_renting.model.car;
import com.carrenting.car_renting.model.owner;
import com.carrenting.car_renting.service.carservice;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * API cho chủ xe (đường dẫn /api/owner/...).
 * Chủ xe chỉ thấy và sửa xe của mình, và các đơn đặt những xe đó.
 * Người đang đăng nhập lấy từ session, FE không cần gửi ownerId.
 */
@RestController
@RequestMapping("/api/owner")
public class ownerportalcontroller {

    // Chủ xe được đổi trạng thái đơn sang các giá trị này
    private static final Set<String> OWNER_BOOKING_STATUSES = Set.of("CONFIRMED", "ONGOING", "COMPLETED", "CANCELLED");
    // Chủ xe tự ẩn/hiện xe, nhưng không tự duyệt xe mới (PENDING -> ACTIVE là việc của admin)
    private static final Set<String> OWNER_CAR_STATUSES = Set.of("ACTIVE", "HIDDEN", "MAINTENANCE");

    private final cardao carDao;
    private final bookingdao bookingDao;
    private final ownerdao ownerDao;
    private final carservice carService;
    private final carcontroller carController;
    private final bookingcontroller bookingController;

    public ownerportalcontroller(cardao carDao, bookingdao bookingDao, ownerdao ownerDao, carservice carService,
                                 carcontroller carController, bookingcontroller bookingController) {
        this.carDao = carDao;
        this.bookingDao = bookingDao;
        this.ownerDao = ownerDao;
        this.carService = carService;
        this.carController = carController;
        this.bookingController = bookingController;
    }

    // ---------- Xe ----------

    @GetMapping("/cars")
    public ResponseEntity<?> myCars(HttpServletRequest request) {
        Integer ownerId = currentUserId(request);
        return ResponseEntity.ok(carDao.findByOwner_UserId(ownerId));
    }

    @PostMapping("/cars")
    public ResponseEntity<?> createCar(@RequestBody car newCar, HttpServletRequest request) {
        owner me = ownerDao.findById(currentUserId(request)).orElse(null);
        if (me == null) {
            return forbidden();
        }
        newCar.setCarId(null);
        newCar.setOwner(me);
        newCar.setStatus("PENDING"); // xe mới phải chờ admin duyệt
        car created = carService.createCar(newCar);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/cars/{id}")
    public ResponseEntity<?> updateCar(@PathVariable Integer id, @RequestBody car updated, HttpServletRequest request) {
        car existing = carService.getCarById(id);
        if (!ownsCar(existing, currentUserId(request))) {
            return forbidden();
        }
        String current = existing.getStatus() == null ? "" : existing.getStatus().toUpperCase();
        String wanted = updated.getStatus() == null ? current : updated.getStatus().trim().toUpperCase();
        if ("PENDING".equals(current) || !OWNER_CAR_STATUSES.contains(wanted)) {
            wanted = current; // xe chờ duyệt giữ nguyên trạng thái
        }
        updated.setStatus(wanted);
        return ResponseEntity.ok(carService.updateCar(id, updated));
    }

    @DeleteMapping("/cars/{id}")
    public ResponseEntity<?> deleteCar(@PathVariable Integer id, HttpServletRequest request) {
        car existing = carService.getCarById(id);
        if (!ownsCar(existing, currentUserId(request))) {
            return forbidden();
        }
        // Dùng lại kiểm tra "xe đang có đơn thì không xóa" của carcontroller
        return carController.deleteCar(id);
    }

    // ---------- Đơn đặt xe ----------

    @GetMapping("/bookings")
    public ResponseEntity<?> myBookings(HttpServletRequest request) {
        Integer ownerId = currentUserId(request);
        List<bookingcontroller.bookingresponse> list = carDao.findByOwner_UserId(ownerId).stream()
                .flatMap(c -> bookingDao.findByCar_CarId(c.getCarId()).stream())
                .sorted(Comparator.comparing(booking::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(bookingcontroller.bookingresponse::from)
                .toList();
        return ResponseEntity.ok(list);
    }

    @PatchMapping("/bookings/{id}/status")
    public ResponseEntity<?> updateBookingStatus(@PathVariable Integer id,
                                                 @RequestBody Map<String, Object> body,
                                                 HttpServletRequest request) {
        booking b = bookingDao.findById(id).orElse(null);
        if (b == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Booking not found."));
        }
        if (b.getCar() == null || !ownsCar(b.getCar(), currentUserId(request))) {
            return forbidden();
        }
        Object raw = body == null ? null : body.get("status");
        String status = raw == null ? "" : String.valueOf(raw).trim().toUpperCase();
        if (!OWNER_BOOKING_STATUSES.contains(status)) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid status: " + raw));
        }
        // Dùng lại xử lý của bookingcontroller (km thực tế, trạng thái thanh toán)
        return bookingController.updateStatus(id, body, null, null, request);
    }

    // ---------- Hàm phụ ----------

    private static Integer currentUserId(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object id = session == null ? null : session.getAttribute(authfilter.SESSION_USER_ID);
        return id instanceof Integer i ? i : null;
    }

    private static boolean ownsCar(car c, Integer userId) {
        return c != null && c.getOwner() != null && userId != null && userId.equals(c.getOwner().getUserId());
    }

    private static ResponseEntity<?> forbidden() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "This car does not belong to you."));
    }
}
