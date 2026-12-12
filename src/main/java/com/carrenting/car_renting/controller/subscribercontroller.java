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

import com.carrenting.car_renting.service.subscriberservice;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/subscribers")
public class subscribercontroller {

    private static final String EMAIL_REGEX = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";

    private final subscriberservice subscriberService;

    public subscribercontroller(subscriberservice subscriberService) {
        this.subscriberService = subscriberService;
    }

    public record subscriberrequest(
            @NotBlank(message = "Email is required.")
            @Size(max = 100, message = "Email must be at most 100 characters.")
            @Pattern(regexp = EMAIL_REGEX, message = "Email is not valid.")
            String email) {

        public subscriberrequest {
            email = email == null ? null : email.trim();
        }
    }

    @PostMapping
    public ResponseEntity<?> subscribe(@Valid @RequestBody subscriberrequest body, BindingResult bindingResult) {
        if (bindingResult.hasErrors()) {
            return validationError(bindingResult);
        }
        if (!subscriberService.subscribe(body.email())) {
            return ResponseEntity.ok(Map.of("message", "This email is already subscribed."));
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("message", "Subscribed successfully."));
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
