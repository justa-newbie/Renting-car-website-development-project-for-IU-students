package com.carrenting.car_renting.controller;

import com.carrenting.car_renting.dao.userdao;
import com.carrenting.car_renting.exception.ResourceNotFoundException;
import com.carrenting.car_renting.filter.authfilter;
import com.carrenting.car_renting.model.user;
import com.carrenting.car_renting.service.UserService;
import com.carrenting.car_renting.util.auditlogger;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
public class usercontroller {

    private final userdao userDao;
    private final auditlogger auditLogger;
    private final UserService userService;

    public usercontroller(userdao userDao, auditlogger auditLogger, UserService userService) {
        this.userDao = userDao;
        this.auditLogger = auditLogger;
        this.userService = userService;
    }

    public record updateprofilerequest(
            @Size(max = 100, message = "Full name must be at most 100 characters.")
            String fullName,

            @Email(message = "Email is not valid.")
            @Size(max = 100, message = "Email must be at most 100 characters.")
            String email,

            @Pattern(regexp = "^[+0-9 .()-]{8,25}$", message = "Phone number is not valid.")
            String phoneNumber) {
    }

    public record changepasswordrequest(
            @NotBlank(message = "Current password is required.")
            @Size(max = 128, message = "Password is too long.")
            String currentPassword,

            @NotBlank(message = "New password is required.")
            @Size(max = 128, message = "Password is too long.")
            String newPassword) {
    }

    // ---------------------------------------------------------------- self-service

    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser(HttpServletRequest request) {
        Integer userId = sessionUserId(request);
        if (userId == null) {
            return unauthorized();
        }
        try {
            user found = userService.getUserById(userId);
            if (!found.isActive()) {
                invalidateSession(request);
                return error(HttpStatus.FORBIDDEN, "ACCOUNT_DEACTIVATED", "Account is deactivated.", null);
            }
            return ResponseEntity.ok(UserService.UserProfile.from(found));
        } catch (ResourceNotFoundException ex) {
            invalidateSession(request);
            return unauthorized();
        }
    }

    @PatchMapping("/me")
    public ResponseEntity<?> updateCurrentUser(
            @Valid @RequestBody updateprofilerequest body,
            BindingResult bindingResult,
            HttpServletRequest request) {
        Integer userId = sessionUserId(request);
        if (userId == null) {
            return unauthorized();
        }
        if (bindingResult.hasErrors()) {
            return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Validation failed.",
                    toFieldErrors(bindingResult));
        }
        try {
            user saved = userService.updateProfile(userId, body.fullName(), body.email(), body.phoneNumber());
            HttpSession session = request.getSession(false);
            if (session != null) {
                // authfilter and auditlogger use the session email as the principal
                session.setAttribute(authfilter.SESSION_USER_EMAIL, saved.getEmail());
            }
            return ResponseEntity.ok(UserService.UserProfile.from(saved));
        } catch (UserService.ValidationException ex) {
            return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Validation failed.", ex.getFieldErrors());
        } catch (UserService.DuplicateUserException ex) {
            return error(HttpStatus.CONFLICT, "DUPLICATE_USER",
                    "Email or phone number is already registered.", ex.getFieldErrors());
        } catch (ResourceNotFoundException ex) {
            invalidateSession(request);
            return unauthorized();
        }
    }

    @PutMapping("/me/password")
    public ResponseEntity<?> changeCurrentUserPassword(
            @Valid @RequestBody changepasswordrequest body,
            BindingResult bindingResult,
            HttpServletRequest request) {
        Integer userId = sessionUserId(request);
        if (userId == null) {
            return unauthorized();
        }
        if (bindingResult.hasErrors()) {
            return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Validation failed.",
                    toFieldErrors(bindingResult));
        }
        try {
            userService.changePassword(userId, body.currentPassword(), body.newPassword());
        } catch (UserService.InvalidPasswordException ex) {
            return error(HttpStatus.BAD_REQUEST, "INVALID_CURRENT_PASSWORD", ex.getMessage(),
                    Map.of("currentPassword", ex.getMessage()));
        } catch (UserService.ValidationException ex) {
            return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Validation failed.", ex.getFieldErrors());
        } catch (ResourceNotFoundException ex) {
            invalidateSession(request);
            return unauthorized();
        }
        request.changeSessionId(); // rotate the id of the current session after a credential change
        return ResponseEntity.ok(Map.of("message", "Password updated successfully."));
    }

    // ---------------------------------------------------------------- admin (unchanged)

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
    public ResponseEntity<user> updateActiveStatus(@PathVariable Integer id, @RequestParam boolean active) {
        return userDao.findById(id)
                .map(existing -> {
                    existing.setActive(active);
                    user saved = userDao.save(existing);
                    auditLogger.logCurrentAdmin("UPDATE_USER_STATUS", "USER", String.valueOf(id),
                            "Set active=" + active);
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

    // ---------------------------------------------------------------- helpers

    private static Integer sessionUserId(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object id = session.getAttribute(authfilter.SESSION_USER_ID);
        return (id instanceof Integer) ? (Integer) id : null;
    }

    private static void invalidateSession(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    private static ResponseEntity<Map<String, Object>> unauthorized() {
        return error(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Please login first.", null);
    }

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
