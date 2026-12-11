package com.carrenting.car_renting.controller;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.carrenting.car_renting.exception.resourcenotfoundexception;
import com.carrenting.car_renting.filter.authfilter;
import com.carrenting.car_renting.model.driver;
import com.carrenting.car_renting.service.driverservice;
import com.carrenting.car_renting.util.auditlogger;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/admin/drivers")
public class drivercontroller {

    private final driverservice driverService;
    private final auditlogger auditLogger;

    public drivercontroller(driverservice driverService, auditlogger auditLogger) {
        this.driverService = driverService;
        this.auditLogger = auditLogger;
    }

    public record driverrequest(
            @NotBlank @Size(max = 100) String fullName,
            @NotBlank @Pattern(regexp = "^\\+?[0-9]{8,15}$") String phoneNumber,
            @NotBlank @Size(max = 50) String licenseNumber,
            @NotBlank @Size(max = 10) String licenseClass,
            @NotNull LocalDate licenseExpiryDate,
            @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal feePerDay,
            Boolean active) {

        public driverrequest {
            fullName = fullName == null ? null : fullName.trim();
            phoneNumber = phoneNumber == null ? null : phoneNumber.replaceAll("[ .()-]", "");
            licenseNumber = licenseNumber == null ? null : licenseNumber.trim();
            licenseClass = licenseClass == null ? null : licenseClass.trim().toUpperCase();
        }

        driverservice.DriverInput toInput() {
            return new driverservice.DriverInput(fullName, phoneNumber, licenseNumber, licenseClass,
                    licenseExpiryDate, feePerDay, active);
        }
    }

    @GetMapping
    public ResponseEntity<List<driver>> getAll(HttpServletRequest request) {
        if (!isAdmin(request)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(driverService.getAllDrivers());
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getOne(@PathVariable Integer id, HttpServletRequest request) {
        if (!isAdmin(request)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        try {
            return ResponseEntity.ok(driverService.getDriverById(id));
        } catch (resourcenotfoundexception ex) {
            return message(HttpStatus.NOT_FOUND, ex.getMessage());
        }
    }

    @PostMapping
    public ResponseEntity<?> create(
            @Valid @RequestBody driverrequest body, BindingResult result, HttpServletRequest request) {
        if (!isAdmin(request)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        if (result.hasErrors()) {
            return invalid(result);
        }
        try {
            driver saved = driverService.createDriver(body.toInput());
            audit("CREATE_DRIVER", saved.getDriverId());
            return ResponseEntity.status(HttpStatus.CREATED).body(saved);
        } catch (driverservice.DriverConflictException ex) {
            return message(HttpStatus.CONFLICT, ex.getMessage());
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(
            @PathVariable Integer id,
            @Valid @RequestBody driverrequest body, BindingResult result, HttpServletRequest request) {
        if (!isAdmin(request)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        if (result.hasErrors()) {
            return invalid(result);
        }
        try {
            driver saved = driverService.updateDriver(id, body.toInput());
            audit("UPDATE_DRIVER", id);
            return ResponseEntity.ok(saved);
        } catch (resourcenotfoundexception ex) {
            return message(HttpStatus.NOT_FOUND, ex.getMessage());
        } catch (driverservice.DriverConflictException ex) {
            return message(HttpStatus.CONFLICT, ex.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Integer id, HttpServletRequest request) {
        if (!isAdmin(request)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        try {
            driverService.deleteDriver(id);
            audit("DELETE_DRIVER", id);
            return ResponseEntity.noContent().build();
        } catch (resourcenotfoundexception ex) {
            return message(HttpStatus.NOT_FOUND, ex.getMessage());
        } catch (driverservice.DriverConflictException ex) {
            return message(HttpStatus.CONFLICT, ex.getMessage());
        }
    }

    private void audit(String action, Integer id) {
        auditLogger.logCurrentAdmin(action, "DRIVER", String.valueOf(id), action);
    }

    private static ResponseEntity<Map<String, String>> message(HttpStatus status, String text) {
        return ResponseEntity.status(status).body(Map.of("message", text));
    }

    private static ResponseEntity<Map<String, Object>> invalid(BindingResult result) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        result.getFieldErrors().forEach(e -> fieldErrors.putIfAbsent(e.getField(), e.getDefaultMessage()));
        return ResponseEntity.badRequest()
                .body(Map.of("message", "Validation failed.", "fieldErrors", fieldErrors));
    }

    private static boolean isAdmin(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session != null && "ADMIN".equals(session.getAttribute(authfilter.SESSION_USER_ROLE));
    }
}
