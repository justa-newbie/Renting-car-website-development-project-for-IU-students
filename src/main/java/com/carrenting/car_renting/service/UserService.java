// service/UserService.java
package com.carrenting.car_renting.service;

import com.carrenting.car_renting.model.admin;
import com.carrenting.car_renting.model.owner;
import com.carrenting.car_renting.model.renter;
import com.carrenting.car_renting.model.user;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public interface UserService {

    Page<user> getAllUsers(Pageable pageable);

    List<user> getAllUsers();

    user getUserById(Integer id);

    user getUserByEmail(String email);

    user updateActiveStatus(Integer id, boolean active);

    void deleteUser(Integer id);

    /**
     * Self-service sign-up. requestedRole may be null/blank (defaults to RENTER) or RENTER / OWNER.
     * ADMIN accounts can never be created here.
     *
     * @throws ValidationException    invalid input (400)
     * @throws DuplicateUserException email or phone already registered (409)
     */
    user register(String fullName, String email, String phoneNumber, String rawPassword, String requestedRole);

    /**
     * PATCH semantics: a null argument means "leave unchanged".
     */
    user updateProfile(Integer userId, String fullName, String email, String phoneNumber);

    /**
     * @throws InvalidPasswordException current password does not match (400)
     * @throws ValidationException      new password breaks the policy or equals the current one (400)
     */
    void changePassword(Integer userId, String currentPassword, String newPassword);

    /**
     * Role name as stored in users.role: ADMIN, RENTER or OWNER.
     * Falls back to the entity class, because the role field is not populated on a newly inserted entity.
     */
    static String roleName(user u) {
        if (u.getRole() != null) {
            return u.getRole().name();
        }
        if (u instanceof admin) {
            return "ADMIN";
        }
        if (u instanceof owner) {
            return "OWNER";
        }
        if (u instanceof renter) {
            return "RENTER";
        }
        return null;
    }

    /** Safe response shape: never contains the password hash or lazy associations. */
    record UserProfile(
            Integer userId,
            String fullName,
            String email,
            String phoneNumber,
            String role,
            boolean active,
            boolean emailVerified,
            LocalDateTime lastLogin,
            LocalDateTime createdAt) {

        public static UserProfile from(user u) {
            return new UserProfile(
                    u.getUserId(),
                    u.getFullName(),
                    u.getEmail(),
                    u.getPhoneNumber(),
                    UserService.roleName(u),
                    u.isActive(),
                    u.isEmailVerified(),
                    u.getLastLogin(),
                    u.getCreatedAt());
        }
    }

    class ValidationException extends RuntimeException {
        private final Map<String, String> fieldErrors;

        public ValidationException(Map<String, String> fieldErrors) {
            super("Validation failed");
            this.fieldErrors = Collections.unmodifiableMap(new LinkedHashMap<>(fieldErrors));
        }

        public Map<String, String> getFieldErrors() {
            return fieldErrors;
        }
    }

    class DuplicateUserException extends RuntimeException {
        private final Map<String, String> fieldErrors;

        public DuplicateUserException(Map<String, String> fieldErrors) {
            super("Duplicate user");
            this.fieldErrors = Collections.unmodifiableMap(new LinkedHashMap<>(fieldErrors));
        }

        public Map<String, String> getFieldErrors() {
            return fieldErrors;
        }
    }

    class InvalidPasswordException extends RuntimeException {
        public InvalidPasswordException(String message) {
            super(message);
        }
    }
}
