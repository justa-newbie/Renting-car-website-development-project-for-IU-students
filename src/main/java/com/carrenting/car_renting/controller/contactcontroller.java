package com.carrenting.car_renting.controller;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.carrenting.car_renting.service.contactservice;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/contact")
public class contactcontroller {

    private static final String EMAIL_REGEX = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";

    private final contactservice contactService;

    public contactcontroller(contactservice contactService) {
        this.contactService = contactService;
    }

    public record contactrequest(
            @NotBlank(message = "Name is required.")
            @Size(max = 100, message = "Name must be at most 100 characters.")
            String name,

            @NotBlank(message = "Email is required.")
            @Size(max = 100, message = "Email must be at most 100 characters.")
            @Pattern(regexp = EMAIL_REGEX, message = "Email is not valid.")
            String email,

            @Size(max = 150, message = "Subject must be at most 150 characters.")
            String subject,

            @NotBlank(message = "Message is required.")
            @Size(max = 2000, message = "Message must be at most 2000 characters.")
            String message) {

        public contactrequest {
            name = name == null ? null : name.trim();
            email = email == null ? null : email.trim();
            subject = subject == null ? null : subject.trim();
            message = message == null ? null : message.trim();
        }
    }

    @PostMapping
    public ResponseEntity<?> submit(@Valid @RequestBody contactrequest body, BindingResult bindingResult) {
        if (bindingResult.hasErrors()) {
            return validationError(bindingResult);
        }
        contactService.submit(body.name(), body.email(), body.subject(), body.message());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("message", "Your message has been received."));
    }

    /** Same error shape as usercontroller. */
    private static ResponseEntity<Map<String, Object>> validationError(BindingResult result) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError fieldError : result.getFieldErrors()) {
            fieldErrors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", HttpStatus.BAD_REQUEST.value());
        body.put("code", "VALIDATION_ERROR");
        body.put("message", "Validation failed.");
        body.put("error", "Validation failed.");
        body.put("timestamp", LocalDateTime.now().toString());
        body.put("fieldErrors", fieldErrors);
        return ResponseEntity.badRequest().body(body);
    }
}
