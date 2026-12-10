package com.carrenting.car_renting.controller;

import com.carrenting.car_renting.dao.userdao;
import com.carrenting.car_renting.exception.ResourceNotFoundException;
import com.carrenting.car_renting.filter.authfilter;
import com.carrenting.car_renting.model.user;
import com.carrenting.car_renting.service.UserService;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class authcontroller {

    private static final String AUTH_ROLE_COOKIE = "AUTH_ROLE";

    private final userdao userDao;
    private final UserService userService;
    private final passwordutil passwordUtil;
    private final logintracker loginTracker;
    private final cookieutil cookieUtil;

    public authcontroller(
            userdao userDao,
            UserService userService,
            passwordutil passwordUtil,
            logintracker loginTracker,
            cookieutil cookieUtil) {
        this.userDao = userDao;
        this.userService = userService;
        this.passwordUtil = passwordUtil;
        this.loginTracker = loginTracker;
        this.cookieUtil = cookieUtil;
    }

    public record registerrequest(
            @NotBlank(message = "Full name is required.")
            @Size(max = 100, message = "Full name must be at most 100 characters.")
            String fullName,

            @NotBlank(message = "Email is required.")
            @Email(message = "Email is not valid.")
            @Size(max = 100, message = "Email must be at most 100 characters.")
            String email,

            @NotBlank(message = "Phone number is required.")
            @Pattern(regexp = "^[+0-9 .()-]{8,25}$", message = "Phone number is not valid.")
            String phoneNumber,

            @NotBlank(message = "Password is required.")
            @Size(max = 128, message = "Password is too long.")
            String password,

            String role) {
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(
            @Valid @RequestBody registerrequest body,
            BindingResult bindingResult) {
        if (bindingResult.hasErrors()) {
            return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Validation failed.",
                    toFieldErrors(bindingResult));
        }
        try {
            user created = userService.register(
                    body.fullName(), body.email(), body.phoneNumber(), body.password(), body.role());
            return ResponseEntity.status(HttpStatus.CREATED).body(UserService.UserProfile.from(created));
        } catch (UserService.ValidationException ex) {
            return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Validation failed.", ex.getFieldErrors());
        } catch (UserService.DuplicateUserException ex) {
            return error(HttpStatus.CONFLICT, "DUPLICATE_USER",
                    "Email or phone number is already registered.", ex.getFieldErrors());
        }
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
        // normalized so the lockout counter cannot be bypassed by changing the letter case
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
                    .body(Map.of("error", "Account is deactivated."));
        }

        loginTracker.recordSuccess(email);
        foundUser.setLastLogin(LocalDateTime.now());
        userDao.save(foundUser);

        // ADMIN / RENTER / OWNER, as stored in users.role
        String resolvedRole = UserService.roleName(foundUser);

        boolean hadSession = request.getSession(false) != null;
        HttpSession session = request.getSession(true);
        if (hadSession) {
            request.changeSessionId(); // prevents session fixation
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
                "role", resolvedRole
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

    /**
     * Same shape as before (userId, email, role) plus fullName and the other profile fields.
     * The values come from the database, so a deleted or deactivated account ends its session here.
     */
    @GetMapping("/me")
    public ResponseEntity<?> currentUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object sessionUserId = (session == null) ? null : session.getAttribute(authfilter.SESSION_USER_ID);
        if (!(sessionUserId instanceof Integer)) {
            return error(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Not logged in.", null);
        }
        try {
            user found = userService.getUserById((Integer) sessionUserId);
            if (!found.isActive()) {
                session.invalidate();
                return error(HttpStatus.FORBIDDEN, "ACCOUNT_DEACTIVATED", "Account is deactivated.", null);
            }
            return ResponseEntity.ok(UserService.UserProfile.from(found));
        } catch (ResourceNotFoundException ex) {
            session.invalidate();
            return error(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Not logged in.", null);
        }
    }

    // ---- helpers ----

    /** {status, code, message, timestamp, fieldErrors} plus the legacy "error" key used by the filters and login. */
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
