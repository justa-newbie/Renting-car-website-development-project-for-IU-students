package com.carrenting.car_renting.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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
        if (!foundUser.isActive()) {
            invalidateSession(request);
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    "code", "ACCOUNT_DEACTIVATED",
                    "message", "Account is deactivated."
            ));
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
        if (!foundUser.isActive()) {
            invalidateSession(request);
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    "code", "ACCOUNT_DEACTIVATED",
                    "message", "Account is deactivated."
            ));
        }

        String name = body.get("name") != null ? body.get("name") : body.get("fullName");
        String email = body.get("email");
        String phone = body.get("phone") != null ? body.get("phone") : body.get("phoneNumber");
        String licenseNumber = body.get("license");

        if (name != null && !name.isBlank()) {
            foundUser.setFullName(name.trim());
        }

        if (email != null && !email.isBlank()) {
            String normalizedEmail = email.trim().toLowerCase();
            if (!normalizedEmail.equalsIgnoreCase(foundUser.getEmail())) {
                if (userDao.existsByEmail(normalizedEmail)) {
                    return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                            "code", "EMAIL_EXISTS",
                            "message", "Email is already registered."
                    ));
                }
                foundUser.setEmail(normalizedEmail);
            }
        }

        if (phone != null && !phone.isBlank()) {
            String normalizedPhone = phone.trim();
            if (!normalizedPhone.equals(foundUser.getPhoneNumber())) {
                if (userDao.existsByPhoneNumber(normalizedPhone)) {
                    return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                            "code", "PHONE_EXISTS",
                            "message", "Phone number is already registered."
                    ));
                }
                foundUser.setPhoneNumber(normalizedPhone);
            }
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
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.setAttribute(authfilter.SESSION_USER_EMAIL, saved.getEmail());
        }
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
        if (!foundUser.isActive()) {
            invalidateSession(request);
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    "code", "ACCOUNT_DEACTIVATED",
                    "message", "Account is deactivated."
            ));
        }

        String oldPassword = body.get("oldPassword") != null
                ? body.get("oldPassword")
                : body.get("currentPassword");
        String newPassword = body.get("newPassword");

        if (oldPassword == null || newPassword == null || newPassword.length() < 6 || newPassword.length() > 128) {
            return ResponseEntity.badRequest().body(Map.of(
                    "message", "Valid oldPassword/currentPassword and newPassword (6-128 chars) are required."
            ));
        }
        if (!passwordUtil.matches(oldPassword, foundUser.getPasswordHash())) {
            return ResponseEntity.badRequest().body(Map.of(
                    "code", "INVALID_PASSWORD",
                    "message", "Current password is incorrect."
            ));
        }
        foundUser.setPasswordHash(passwordUtil.hashPassword(newPassword));
        userDao.save(foundUser);
        request.changeSessionId();
        return ResponseEntity.noContent().build();
    }

    private user resolveSessionUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object id = session.getAttribute(authfilter.SESSION_USER_ID);
        if (!(id instanceof Integer userId)) {
            return null;
        }
        user found = userDao.findById(userId).orElse(null);
        if (found == null) {
            session.invalidate();
        }
        return found;
    }

    private static void invalidateSession(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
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
