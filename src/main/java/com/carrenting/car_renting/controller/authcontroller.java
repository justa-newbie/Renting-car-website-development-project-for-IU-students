package com.carrenting.car_renting.controller;

import com.fasterxml.jackson.annotation.JsonAlias;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.carrenting.car_renting.dao.ownerdao;
import com.carrenting.car_renting.dao.renterdao;
import com.carrenting.car_renting.dao.userdao;
import com.carrenting.car_renting.filter.authfilter;
import com.carrenting.car_renting.model.admin;
import com.carrenting.car_renting.model.owner;
import com.carrenting.car_renting.model.renter;
import com.carrenting.car_renting.model.user;
import com.carrenting.car_renting.util.cookieutil;
import com.carrenting.car_renting.util.logintracker;
import com.carrenting.car_renting.util.passwordutil;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/auth")
public class authcontroller {

    private static final String AUTH_ROLE_COOKIE = "AUTH_ROLE";

    private final userdao userDao;
    private final renterdao renterDao;
    private final ownerdao ownerDao;
    private final passwordutil passwordUtil;
    private final logintracker loginTracker;
    private final cookieutil cookieUtil;

    public authcontroller(
            userdao userDao,
            renterdao renterDao,
            ownerdao ownerDao,
            passwordutil passwordUtil,
            logintracker loginTracker,
            cookieutil cookieUtil) {
        this.userDao = userDao;
        this.renterDao = renterDao;
        this.ownerDao = ownerDao;
        this.passwordUtil = passwordUtil;
        this.loginTracker = loginTracker;
        this.cookieUtil = cookieUtil;
    }

    public record registerrequest(
            @NotBlank(message = "Full name is required.")
            @Size(max = 100, message = "Full name must be at most 100 characters.")
            @JsonAlias("name")
            String fullName,

            @NotBlank(message = "Email is required.")
            @Email(message = "Email is not valid.")
            @Size(max = 100, message = "Email must be at most 100 characters.")
            String email,

            @NotBlank(message = "Phone number is required.")
            @Pattern(regexp = "^[+0-9 .()-]{8,25}$", message = "Phone number is not valid.")
            @JsonAlias("phone")
            String phoneNumber,

            @NotBlank(message = "Password is required.")
            @Size(min = 6, max = 128, message = "Password must be between 6 and 128 characters.")
            String password,

            // "owner" = chủ xe, còn lại là người thuê
            String role) {
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(
            @RequestBody Map<String, String> credentials,
            HttpServletRequest request,
            HttpServletResponse response) {

        String rawEmail = credentials.get("email");
        String password = credentials.get("password");

        if (rawEmail == null || rawEmail.isBlank() || password == null || password.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Email and password are required."));
        }

        String email = rawEmail.trim().toLowerCase();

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

        String resolvedRole = roleOf(foundUser);

        boolean hadSession = request.getSession(false) != null;
        HttpSession session = request.getSession(true);
        if (hadSession) {
            request.changeSessionId();
        }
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
            @Valid @RequestBody registerrequest body,
            BindingResult bindingResult,
            HttpServletRequest request,
            HttpServletResponse response) {

        if (bindingResult.hasErrors()) {
            return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Validation failed.",
                    toFieldErrors(bindingResult));
        }

        String normalizedEmail = body.email().trim().toLowerCase();
        String normalizedPhone = body.phoneNumber().trim();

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

        boolean wantsOwner = "owner".equalsIgnoreCase(body.role());
        user newUser = wantsOwner ? new owner() : new renter();
        newUser.setFullName(body.fullName().trim());
        newUser.setEmail(normalizedEmail);
        newUser.setPhoneNumber(normalizedPhone);
        newUser.setPasswordHash(passwordUtil.hashPassword(body.password()));
        newUser.setActive(true);
        user saved = wantsOwner ? ownerDao.save((owner) newUser) : renterDao.save((renter) newUser);
        String savedRole = roleOf(saved);

        boolean hadSession = request.getSession(false) != null;
        HttpSession session = request.getSession(true);
        if (hadSession) {
            request.changeSessionId();
        }
        session.setAttribute(authfilter.SESSION_USER_ID, saved.getUserId());
        session.setAttribute(authfilter.SESSION_USER_EMAIL, saved.getEmail());
        session.setAttribute(authfilter.SESSION_USER_ROLE, savedRole);
        cookieUtil.addCookie(response, AUTH_ROLE_COOKIE, savedRole, 3600, true);

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "message", "Registration successful",
                "userId", saved.getUserId(),
                "fullName", saved.getFullName(),
                "email", saved.getEmail(),
                "role", savedRole,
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
        Object sessionUserId = (session == null) ? null : session.getAttribute(authfilter.SESSION_USER_ID);
        if (!(sessionUserId instanceof Integer userId)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Not logged in.", "message", "Not logged in."));
        }
        user foundUser = userDao.findById(userId).orElse(null);
        if (foundUser == null) {
            session.invalidate();
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Not logged in.", "message", "Not logged in."));
        }
        if (!foundUser.isActive()) {
            session.invalidate();
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of(
                            "code", "ACCOUNT_DEACTIVATED",
                            "error", "Account is deactivated.",
                            "message", "Account is deactivated."
                    ));
        }
        Map<String, Object> dto = toUserDto(foundUser);
        return ResponseEntity.ok(Map.of(
                "userId", foundUser.getUserId(),
                "email", foundUser.getEmail(),
                "role", session.getAttribute(authfilter.SESSION_USER_ROLE),
                "user", dto
        ));
    }

    /** Vai trò lưu trong session: ADMIN, OWNER hoặc USER (người thuê). */
    public static String roleOf(user u) {
        if (u instanceof admin) return "ADMIN";
        if (u instanceof owner) return "OWNER";
        return "USER";
    }

    public static Map<String, Object> toUserDto(user u) {
        Map<String, Object> dto = new LinkedHashMap<>();
        dto.put("id", u.getUserId());
        dto.put("name", u.getFullName());
        dto.put("email", u.getEmail());
        dto.put("phone", u.getPhoneNumber());
        dto.put("role", roleOf(u).toLowerCase());
        dto.put("blocked", !u.isActive());
        String license = "";
        if (u instanceof renter r && r.getDriverLicense() != null) {
            license = r.getDriverLicense().getLicenseNumber();
        }
        dto.put("license", license);
        dto.put("createdAt", u.getCreatedAt() != null ? u.getCreatedAt().toLocalDate().toString() : null);
        return dto;
    }

    private static ResponseEntity<Map<String, Object>> error(
            HttpStatus status, String code, String message, Map<String, String> fieldErrors) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", status.value());
        body.put("code", code);
        body.put("message", message);
        body.put("error", message);
        body.put("timestamp", LocalDateTime.now().toString());
        body.put("fieldErrors", fieldErrors == null ? Map.of() : fieldErrors);
        return ResponseEntity.status(status).body(body);
    }

    private static Map<String, String> toFieldErrors(BindingResult result) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fieldError : result.getFieldErrors()) {
            errors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }
        return errors;
    }
}
