package com.carrenting.car_renting.controller;

import com.carrenting.car_renting.dao.driverlicensedao;
import com.carrenting.car_renting.dao.userdao;
import com.carrenting.car_renting.filter.authfilter;
import com.carrenting.car_renting.model.driverlicense;
import com.carrenting.car_renting.model.renter;
import com.carrenting.car_renting.model.user;
import com.carrenting.car_renting.util.auditlogger;
import com.carrenting.car_renting.util.passwordutil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
public class usercontroller {

    private final userdao userDao;
    private final driverlicensedao licenseDao;
    private final passwordutil passwordUtil;
    private final auditlogger auditLogger;

    public usercontroller(
            userdao userDao,
            driverlicensedao licenseDao,
            passwordutil passwordUtil,
            auditlogger auditLogger) {
        this.userDao = userDao;
        this.licenseDao = licenseDao;
        this.passwordUtil = passwordUtil;
        this.auditLogger = auditLogger;
    }

    @GetMapping("/me")
    public ResponseEntity<?> getMyProfile(HttpServletRequest request) {
        user foundUser = resolveSessionUser(request);
        if (foundUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Not logged in."));
        }
        return ResponseEntity.ok(authcontroller.toUserDto(foundUser));
    }

    @PatchMapping("/me")
    public ResponseEntity<?> updateMyProfile(
            @RequestBody Map<String, String> body,
            HttpServletRequest request) {
        user foundUser = resolveSessionUser(request);
        if (foundUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Not logged in."));
        }

        String name = body.get("name") != null ? body.get("name") : body.get("fullName");
        String phone = body.get("phone") != null ? body.get("phone") : body.get("phoneNumber");
        String licenseNumber = body.get("license");

        if (name != null && !name.isBlank()) {
            foundUser.setFullName(name.trim());
        }
        if (phone != null && !phone.isBlank()) {
            foundUser.setPhoneNumber(phone.trim());
        }

        if (licenseNumber != null && foundUser instanceof renter ren) {
            String trimmed = licenseNumber.trim();
            if (!trimmed.isEmpty()) {
                driverlicense dl = licenseDao.findByRenter_UserId(ren.getUserId()).orElse(null);
                if (dl == null) {
                    dl = new driverlicense();
                    dl.setRenter(ren);
                    dl.setLicenseClass("B2");
                    dl.setIssueDate(LocalDate.now());
                    dl.setExpiryDate(LocalDate.now().plusYears(10));
                    dl.setVerificationStatus("PENDING");
                }
                dl.setLicenseNumber(trimmed);
                licenseDao.save(dl);
                ren.setDriverLicense(dl);
            }
        }

        user saved = userDao.save(foundUser);
        return ResponseEntity.ok(authcontroller.toUserDto(saved));
    }

    @PutMapping("/me/password")
    public ResponseEntity<?> changeMyPassword(
            @RequestBody Map<String, String> body,
            HttpServletRequest request) {
        user foundUser = resolveSessionUser(request);
        if (foundUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Not logged in."));
        }
        String oldPassword = body.get("oldPassword");
        String newPassword = body.get("newPassword");
        if (oldPassword == null || newPassword == null || newPassword.length() < 6) {
            return ResponseEntity.badRequest().body(Map.of("message", "Valid oldPassword and newPassword (min 6 chars) are required."));
        }
        if (!passwordUtil.matches(oldPassword, foundUser.getPasswordHash())) {
            return ResponseEntity.badRequest().body(Map.of(
                    "code", "INVALID_PASSWORD",
                    "message", "Current password is incorrect."
            ));
        }
        foundUser.setPasswordHash(passwordUtil.hashPassword(newPassword));
        userDao.save(foundUser);
        return ResponseEntity.noContent().build();
    }

    private user resolveSessionUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Integer userId = (Integer) session.getAttribute(authfilter.SESSION_USER_ID);
        return userId != null ? userDao.findById(userId).orElse(null) : null;
    }

    @GetMapping
    public List<user> getAllUsers() {
        return userDao.findAll();
    }

    @GetMapping("/{id}")
    public ResponseEntity<user> getUserById(@PathVariable Integer id) {
        return userDao.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/email/{email}")
    public ResponseEntity<user> getUserByEmail(@PathVariable String email) {
        return userDao.findByEmail(email)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<user> updateActiveStatus(
            @PathVariable Integer id,
            @RequestParam(required = false) Boolean active,
            @RequestBody(required = false) Map<String, Object> body) {
        Boolean resolvedActive = active;
        if (resolvedActive == null && body != null) {
            if (body.get("active") instanceof Boolean b) {
                resolvedActive = b;
            } else if (body.get("blocked") instanceof Boolean blocked) {
                resolvedActive = !blocked;
            }
        }
        if (resolvedActive == null) {
            return ResponseEntity.badRequest().build();
        }
        final boolean targetActive = resolvedActive;
        return userDao.findById(id)
                .map(existing -> {
                    existing.setActive(targetActive);
                    user saved = userDao.save(existing);
                    auditLogger.logCurrentAdmin("UPDATE_USER_STATUS", "USER", String.valueOf(id),
                            "Set active=" + targetActive);
                    return ResponseEntity.ok(saved);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable Integer id) {
        if (!userDao.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        userDao.deleteById(id);
        auditLogger.logCurrentAdmin("DELETE_USER", "USER", String.valueOf(id), "Deleted user");
        return ResponseEntity.noContent().build();
    }
}
