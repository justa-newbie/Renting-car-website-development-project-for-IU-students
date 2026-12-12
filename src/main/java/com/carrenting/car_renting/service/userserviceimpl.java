package com.carrenting.car_renting.service;

import com.carrenting.car_renting.dao.userdao;
import com.carrenting.car_renting.exception.resourcenotfoundexception;
import com.carrenting.car_renting.model.owner;
import com.carrenting.car_renting.model.renter;
import com.carrenting.car_renting.model.role;
import com.carrenting.car_renting.model.user;
import com.carrenting.car_renting.util.passwordutil;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

@Service
@Transactional(readOnly = true)
public class userserviceimpl implements userservice {

    private static final int MAX_NAME_LENGTH = 100;
    private static final int MAX_EMAIL_LENGTH = 100;

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\+?[0-9]{8,15}$");
    private static final Pattern PHONE_SEPARATORS = Pattern.compile("[ .()-]");

    private static final String NAME_MESSAGE = "Full name is required (max " + MAX_NAME_LENGTH + " characters).";
    private static final String EMAIL_MESSAGE = "A valid email is required (max " + MAX_EMAIL_LENGTH + " characters).";
    private static final String PHONE_MESSAGE = "Phone number must have 8-15 digits, with an optional leading +.";

    private final userdao userDao;
    private final passwordutil passwordUtil;

    public userserviceimpl(userdao userDao, passwordutil passwordUtil) {
        this.userDao = userDao;
        this.passwordUtil = passwordUtil;
    }

    @Override
    public Page<user> getAllUsers(Pageable pageable) {
        return userDao.findAll(pageable);
    }

    @Override
    public List<user> getAllUsers() {
        return userDao.findAll();
    }

    @Override
    public user getUserById(Integer id) {
        return userDao.findById(id)
                .orElseThrow(() -> new resourcenotfoundexception("User", "id", id));
    }

    @Override
    public user getUserByEmail(String email) {
        return userDao.findByEmail(email)
                .orElseThrow(() -> new resourcenotfoundexception("User", "email", email));
    }

    @Override
    @Transactional
    public user updateActiveStatus(Integer id, boolean active) {
        user existing = getUserById(id);
        existing.setActive(active);
        return userDao.save(existing);
    }

    @Override
    @Transactional
    public void deleteUser(Integer id) {
        if (!userDao.existsById(id)) {
            throw new resourcenotfoundexception("User", "id", id);
        }
        userDao.deleteById(id);
    }

    // ---- Logic bổ sung phục vụ API đăng ký, hồ sơ & đổi mật khẩu ----

    @Override
    @Transactional
    public user register(String fullName, String email, String phoneNumber, String rawPassword, String requestedRole) {
        Map<String, String> errors = new LinkedHashMap<>();

        String name = fullName == null ? "" : fullName.trim();
        if (name.isEmpty() || name.length() > MAX_NAME_LENGTH) {
            errors.put("fullName", NAME_MESSAGE);
        }

        String mail = normalizeEmail(email);
        if (!isValidEmail(mail)) {
            errors.put("email", EMAIL_MESSAGE);
        }

        String phone = normalizePhone(phoneNumber);
        if (phone == null) {
            errors.put("phoneNumber", PHONE_MESSAGE);
        }

        String passwordError = checkPolicy(rawPassword);
        if (passwordError != null) {
            errors.put("password", passwordError);
        }

        role target = parseSelfServiceRole(requestedRole);
        if (target == null) {
            errors.put("role", "Role must be RENTER or OWNER.");
        }

        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }

        Map<String, String> duplicates = new LinkedHashMap<>();
        if (userDao.existsByEmail(mail)) {
            duplicates.put("email", "Email is already registered.");
        }
        if (userDao.existsByPhoneNumber(phone)) {
            duplicates.put("phoneNumber", "Phone number is already registered.");
        }
        if (!duplicates.isEmpty()) {
            throw new DuplicateUserException(duplicates);
        }

        user created = (target == role.OWNER) ? new owner() : new renter();
        created.setFullName(name);
        created.setEmail(mail);
        created.setPhoneNumber(phone);
        created.setPasswordHash(passwordUtil.hashPassword(rawPassword));
        created.setActive(true);
        created.setEmailVerified(false);

        try {
            return userDao.saveAndFlush(created);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateUserException(Map.of("account", "Email or phone number is already registered."));
        }
    }

    @Override
    @Transactional
    public user updateProfile(Integer userId, String fullName, String email, String phoneNumber) {
        user existing = getUserById(userId);

        if (fullName == null && email == null && phoneNumber == null) {
            throw new ValidationException(Map.of("body", "Provide at least one of fullName, email, phoneNumber."));
        }

        Map<String, String> errors = new LinkedHashMap<>();
        String newName = null;
        String newEmail = null;
        String newPhone = null;

        if (fullName != null) {
            newName = fullName.trim();
            if (newName.isEmpty() || newName.length() > MAX_NAME_LENGTH) {
                errors.put("fullName", NAME_MESSAGE);
            }
        }
        if (email != null) {
            newEmail = normalizeEmail(email);
            if (!isValidEmail(newEmail)) {
                errors.put("email", EMAIL_MESSAGE);
            }
        }
        if (phoneNumber != null) {
            newPhone = normalizePhone(phoneNumber);
            if (newPhone == null) {
                errors.put("phoneNumber", PHONE_MESSAGE);
            }
        }
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }

        boolean emailChanged = newEmail != null && !newEmail.equalsIgnoreCase(existing.getEmail());
        boolean phoneChanged = newPhone != null && !newPhone.equals(existing.getPhoneNumber());

        Map<String, String> duplicates = new LinkedHashMap<>();
        if (emailChanged && userDao.existsByEmailAndUserIdNot(newEmail, userId)) {
            duplicates.put("email", "Email is already registered.");
        }
        if (phoneChanged && userDao.existsByPhoneNumberAndUserIdNot(newPhone, userId)) {
            duplicates.put("phoneNumber", "Phone number is already registered.");
        }
        if (!duplicates.isEmpty()) {
            throw new DuplicateUserException(duplicates);
        }

        if (newName != null) {
            existing.setFullName(newName);
        }
        if (emailChanged) {
            existing.setEmail(newEmail);
            existing.setEmailVerified(false);
        }
        if (phoneChanged) {
            existing.setPhoneNumber(newPhone);
        }

        try {
            return userDao.saveAndFlush(existing);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateUserException(Map.of("account", "Email or phone number is already registered."));
        }
    }

    @Override
    @Transactional
    public void changePassword(Integer userId, String currentPassword, String newPassword) {
        user existing = getUserById(userId);

        if (!passwordUtil.matches(currentPassword, existing.getPasswordHash())) {
            throw new InvalidPasswordException("Current password is incorrect.");
        }

        String policyError = checkPolicy(newPassword);
        if (policyError != null) {
            throw new ValidationException(Map.of("newPassword", policyError));
        }
        if (passwordUtil.matches(newPassword, existing.getPasswordHash())) {
            throw new ValidationException(
                    Map.of("newPassword", "New password must be different from the current password."));
        }

        existing.setPasswordHash(passwordUtil.hashPassword(newPassword));
        userDao.save(existing);
    }

    /** Returns an error message, or null if the password is acceptable. */
    private static String checkPolicy(String password) {
        if (password == null || password.length() < 8) {
            return "Password must be at least 8 characters.";
        }
        // BCrypt only uses the first 72 bytes
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            return "Password is too long (max 72 bytes).";
        }
        if (password.chars().noneMatch(Character::isLetter) || password.chars().noneMatch(Character::isDigit)) {
            return "Password must contain at least one letter and one digit.";
        }
        return null;
    }

    private static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean isValidEmail(String email) {
        return email != null
                && !email.isEmpty()
                && email.length() <= MAX_EMAIL_LENGTH
                && EMAIL_PATTERN.matcher(email).matches();
    }

    private static String normalizePhone(String phoneNumber) {
        if (phoneNumber == null) {
            return null;
        }
        String cleaned = PHONE_SEPARATORS.matcher(phoneNumber.trim()).replaceAll("");
        return PHONE_PATTERN.matcher(cleaned).matches() ? cleaned : null;
    }

    private static role parseSelfServiceRole(String requestedRole) {
        if (requestedRole == null || requestedRole.isBlank()) {
            return role.RENTER;
        }
        String normalized = requestedRole.trim().toUpperCase(Locale.ROOT);
        if ("RENTER".equals(normalized)) {
            return role.RENTER;
        }
        if ("OWNER".equals(normalized)) {
            return role.OWNER;
        }
        return null;
    }
}
