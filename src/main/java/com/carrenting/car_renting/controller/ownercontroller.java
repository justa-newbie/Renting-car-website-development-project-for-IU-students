package com.carrenting.car_renting.controller;

import com.carrenting.car_renting.dao.ownerdao;
import com.carrenting.car_renting.model.owner;
import com.carrenting.car_renting.util.auditlogger;
import com.carrenting.car_renting.util.passwordutil;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/owners")
public class ownercontroller {

    private final ownerdao ownerDao;
    private final passwordutil passwordUtil;
    private final auditlogger auditLogger;

    public ownercontroller(
            ownerdao ownerDao,
            passwordutil passwordUtil,
            auditlogger auditLogger) {
        this.ownerDao = ownerDao;
        this.passwordUtil = passwordUtil;
        this.auditLogger = auditLogger;
    }

    @GetMapping
    public List<owner> getAllOwners() {
        return ownerDao.findAll();
    }

    @GetMapping("/{id}")
    public ResponseEntity<owner> getOwnerById(@PathVariable Integer id) {
        return ownerDao.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/email/{email}")
    public ResponseEntity<owner> getOwnerByEmail(@PathVariable String email) {
        if (isBlank(email)) {
            return ResponseEntity.badRequest().build();
        }
        return ownerDao.findByEmail(email.trim())
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<owner> createOwner(@RequestBody owner newOwner) {
        if (isBlank(newOwner.getFullName())
                || isBlank(newOwner.getEmail())
                || isBlank(newOwner.getPhoneNumber())
                || isBlank(newOwner.getPasswordHash())) {
            return ResponseEntity.badRequest().build();
        }

        String email = newOwner.getEmail().trim();
        String phone = newOwner.getPhoneNumber().trim();

        if (ownerDao.existsByEmail(email) || ownerDao.existsByPhoneNumber(phone)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }

        newOwner.setUserId(null);
        newOwner.setFullName(newOwner.getFullName().trim());
        newOwner.setEmail(email);
        newOwner.setPhoneNumber(phone);
        newOwner.setPasswordHash(passwordUtil.hashPassword(newOwner.getPasswordHash()));
        newOwner.setActive(true);
        newOwner.setEmailVerified(false);
        newOwner.setLastLogin(null);

        try {
            owner saved = ownerDao.saveAndFlush(newOwner);
            auditLogger.logCurrentAdmin("CREATE_OWNER", "OWNER", String.valueOf(saved.getUserId()),
                    "Created owner email=" + saved.getEmail());
            return ResponseEntity.status(HttpStatus.CREATED).body(saved);
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<owner> updateOwner(
            @PathVariable Integer id,
            @RequestBody owner updated) {
        owner existing = ownerDao.findById(id).orElse(null);
        if (existing == null) {
            return ResponseEntity.notFound().build();
        }

        if (isBlank(updated.getFullName())
                || isBlank(updated.getEmail())
                || isBlank(updated.getPhoneNumber())) {
            return ResponseEntity.badRequest().build();
        }

        String email = updated.getEmail().trim();
        String phone = updated.getPhoneNumber().trim();

        if (ownerDao.existsByEmailAndUserIdNot(email, id)
                || ownerDao.existsByPhoneNumberAndUserIdNot(phone, id)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }

        existing.setFullName(updated.getFullName().trim());
        existing.setEmail(email);
        existing.setPhoneNumber(phone);
        existing.setEmailVerified(updated.isEmailVerified());
        existing.setActive(updated.isActive());
        if (!isBlank(updated.getPasswordHash())) {
            existing.setPasswordHash(passwordUtil.hashPassword(updated.getPasswordHash()));
        }

        try {
            owner saved = ownerDao.saveAndFlush(existing);
            auditLogger.logCurrentAdmin("UPDATE_OWNER", "OWNER", String.valueOf(id),
                    "Updated owner email=" + saved.getEmail());
            return ResponseEntity.ok(saved);
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<owner> updateOwnerStatus(
            @PathVariable Integer id,
            @RequestParam boolean active) {
        owner existing = ownerDao.findById(id).orElse(null);
        if (existing == null) {
            return ResponseEntity.notFound().build();
        }
        existing.setActive(active);
        owner saved = ownerDao.save(existing);
        auditLogger.logCurrentAdmin("SET_OWNER_STATUS", "OWNER", String.valueOf(id),
                "Set active=" + active);
        return ResponseEntity.ok(saved);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteOwner(@PathVariable Integer id) {
        if (!ownerDao.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        try {
            ownerDao.deleteById(id);
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
        auditLogger.logCurrentAdmin("DELETE_OWNER", "OWNER", String.valueOf(id),
                "Deleted owner");
        return ResponseEntity.noContent().build();
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
