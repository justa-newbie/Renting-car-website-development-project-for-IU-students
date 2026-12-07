package com.carrenting.car_renting.controller;

import com.carrenting.car_renting.dao.renterdao;
import com.carrenting.car_renting.dao.userdao;
import com.carrenting.car_renting.filter.authfilter;
import com.carrenting.car_renting.model.admin;
import com.carrenting.car_renting.model.renter;
import com.carrenting.car_renting.model.user;
import com.carrenting.car_renting.util.cookieutil;
import com.carrenting.car_renting.util.logintracker;
import com.carrenting.car_renting.util.passwordutil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class authcontroller {

    private static final String AUTH_ROLE_COOKIE = "AUTH_ROLE";

    private final userdao userDao;
    private final renterdao renterDao;
    private final passwordutil passwordUtil;
    private final logintracker loginTracker;
    private final cookieutil cookieUtil;

    public authcontroller(
            userdao userDao,
            renterdao renterDao,
            passwordutil passwordUtil,
            logintracker loginTracker,
            cookieutil cookieUtil) {
        this.userDao = userDao;
        this.renterDao = renterDao;
        this.passwordUtil = passwordUtil;
        this.loginTracker = loginTracker;
        this.cookieUtil = cookieUtil;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(
            @RequestBody Map<String, String> credentials,
            HttpServletRequest request,
            HttpServletResponse response) {

        String email = credentials.get("email");
        String password = credentials.get("password");

        if (email == null || password == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Email and password are required."));
        }

        if (loginTracker.isBlocked(email)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(Map.of("error", "Too many failed login attempts. Try again later."));
        }

        user foundUser = userDao.findByEmail(email).orElse(null);
        if (foundUser == null || !passwordUtil.matches(password, foundUser.getPasswordHash())) {
            loginTracker.recordFailure(email);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "error", "Invalid email or password.",
                            "remainingAttempts", loginTracker.getRemainingAttempts(email)
                    ));
        }

        if (!foundUser.isActive()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of(
                            "code", "ACCOUNT_BLOCKED",
                            "error", "Account is deactivated.",
                            "message", "Account is deactivated."
                    ));
        }

        loginTracker.recordSuccess(email);
        foundUser.setLastLogin(LocalDateTime.now());
        userDao.save(foundUser);

        String resolvedRole = (foundUser instanceof admin) ? "ADMIN" : "USER";

        HttpSession session = request.getSession(true);
        session.setAttribute(authfilter.SESSION_USER_ID, foundUser.getUserId());
        session.setAttribute(authfilter.SESSION_USER_EMAIL, foundUser.getEmail());
        session.setAttribute(authfilter.SESSION_USER_ROLE, resolvedRole);

        cookieUtil.addCookie(response, AUTH_ROLE_COOKIE, resolvedRole, 3600, true);

        return ResponseEntity.ok(Map.of(
                "message", "Login successful",
                "userId", foundUser.getUserId(),
                "fullName", foundUser.getFullName(),
                "email", foundUser.getEmail(),
                "role", resolvedRole,
                "user", toUserDto(foundUser)
        ));
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(
            @RequestBody Map<String, String> payload,
            HttpServletRequest request,
            HttpServletResponse response) {

        String name = payload.get("name") != null ? payload.get("name") : payload.get("fullName");
        String email = payload.get("email");
        String phone = payload.get("phone") != null ? payload.get("phone") : payload.get("phoneNumber");
        String password = payload.get("password");

        if (name == null || name.isBlank() || email == null || email.isBlank()
                || phone == null || phone.isBlank() || password == null || password.length() < 6) {
            return ResponseEntity.badRequest().body(Map.of(
                    "code", "INVALID_INPUT",
                    "message", "Name, email, phone, and password (min 6 chars) are required."
            ));
        }

        String normalizedEmail = email.trim().toLowerCase();
        String normalizedPhone = phone.trim();

        if (userDao.existsByEmail(normalizedEmail)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "code", "EMAIL_EXISTS",
                    "message", "Email is already registered."
            ));
        }
        if (userDao.existsByPhoneNumber(normalizedPhone)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "code", "PHONE_EXISTS",
                    "message", "Phone number is already registered."
            ));
        }

        renter newRenter = new renter();
        newRenter.setFullName(name.trim());
        newRenter.setEmail(normalizedEmail);
        newRenter.setPhoneNumber(normalizedPhone);
        newRenter.setPasswordHash(passwordUtil.hashPassword(password));
        newRenter.setActive(true);
        renter saved = renterDao.save(newRenter);

        HttpSession session = request.getSession(true);
        session.setAttribute(authfilter.SESSION_USER_ID, saved.getUserId());
        session.setAttribute(authfilter.SESSION_USER_EMAIL, saved.getEmail());
        session.setAttribute(authfilter.SESSION_USER_ROLE, "USER");
        cookieUtil.addCookie(response, AUTH_ROLE_COOKIE, "USER", 3600, true);

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "message", "Registration successful",
                "userId", saved.getUserId(),
                "fullName", saved.getFullName(),
                "email", saved.getEmail(),
                "role", "USER",
                "user", toUserDto(saved)
        ));
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletRequest request, HttpServletResponse response) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        cookieUtil.deleteCookie(response, AUTH_ROLE_COOKIE);
        return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
    }

    @GetMapping("/me")
    public ResponseEntity<?> currentUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute(authfilter.SESSION_USER_ID) == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Not logged in.", "message", "Not logged in."));
        }
        Integer userId = (Integer) session.getAttribute(authfilter.SESSION_USER_ID);
        user foundUser = userDao.findById(userId).orElse(null);
        if (foundUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Not logged in.", "message", "Not logged in."));
        }
        Map<String, Object> dto = toUserDto(foundUser);
        return ResponseEntity.ok(Map.of(
                "userId", foundUser.getUserId(),
                "email", foundUser.getEmail(),
                "role", session.getAttribute(authfilter.SESSION_USER_ROLE),
                "user", dto
        ));
    }

    public static Map<String, Object> toUserDto(user u) {
        Map<String, Object> dto = new LinkedHashMap<>();
        dto.put("id", u.getUserId());
        dto.put("name", u.getFullName());
        dto.put("email", u.getEmail());
        dto.put("phone", u.getPhoneNumber());
        dto.put("role", (u instanceof admin) ? "admin" : "user");
        dto.put("blocked", !u.isActive());
        String license = "";
        if (u instanceof renter r && r.getDriverLicense() != null) {
            license = r.getDriverLicense().getLicenseNumber();
        }
        dto.put("license", license);
        dto.put("createdAt", u.getCreatedAt() != null ? u.getCreatedAt().toLocalDate().toString() : null);
        return dto;
    }
}
