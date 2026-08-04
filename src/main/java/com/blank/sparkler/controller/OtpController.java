package com.blank.sparkler.controller;

import com.blank.sparkler.service.OtpService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/otp")
@RequiredArgsConstructor
public class OtpController {

    private final OtpService otpService;

    @Data
    public static class PhoneRequest {
        @NotBlank
        @Pattern(regexp = "^09\\d{9}$", message = "Phone number must be a valid Iranian phone number")
        private String phoneNumber;
    }

    @Data
    public static class VerifyRequest {
        @NotBlank
        @Pattern(regexp = "^09\\d{9}$", message = "Phone number must be a valid Iranian phone number")
        private String phoneNumber;

        @NotBlank
        private String otp;

        @NotBlank
        private String purpose;
    }

    @PostMapping("/send/registration")
    public ResponseEntity<Void> sendRegistrationOtp(@RequestBody @Validated PhoneRequest request) {
        otpService.sendRegistrationOtp(request.getPhoneNumber());
        // Always return success to avoid revealing if phone number exists
        return ResponseEntity.ok().build();
    }

    @PostMapping("/send/password-reset")
    public ResponseEntity<Void> sendPasswordResetOtp(@RequestBody @Validated PhoneRequest request) {
        otpService.sendPasswordResetOtp(request.getPhoneNumber());
        // Always return success to avoid revealing if phone number exists
        return ResponseEntity.ok().build();
    }

    @PostMapping("/verify")
    public ResponseEntity<VerifyResponse> verifyOtp(@RequestBody @Validated VerifyRequest request) {
        boolean verified = otpService.verifyOtp(request.getPhoneNumber(), request.getPurpose(), request.getOtp());
        return ResponseEntity.ok(new VerifyResponse(verified));
    }

    @Data
    @RequiredArgsConstructor
    public static class VerifyResponse {
        private final boolean verified;
    }
}
