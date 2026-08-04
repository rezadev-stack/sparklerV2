package com.blank.sparkler.service;

import com.blank.sparkler.entity.OtpVerification;
import com.blank.sparkler.properties.SmsProperties;
import com.blank.sparkler.repository.OtpVerificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.keygen.BytesKeyGenerator;
import org.springframework.security.crypto.keygen.KeyGenerators;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class OtpService {

    private final OtpVerificationRepository otpVerificationRepository;
    private final SmsProvider smsProvider;
    private final SmsProperties smsProperties;
    private final PasswordEncoder passwordEncoder;

    private static final String PURPOSE_REGISTRATION = "REGISTRATION";
    private static final String PURPOSE_PASSWORD_RESET = "PASSWORD_RESET";

    public void sendRegistrationOtp(String phoneNumber) {
        sendOtp(phoneNumber, PURPOSE_REGISTRATION);
    }

    public void sendPasswordResetOtp(String phoneNumber) {
        // Always return success to avoid revealing if phone number exists
        sendOtp(phoneNumber, PURPOSE_PASSWORD_RESET);
    }

    @Transactional
    public boolean verifyOtp(String phoneNumber, String purpose, String otp) {
        Optional<OtpVerification> optionalOtp = otpVerificationRepository.findByPhoneNumberAndPurpose(phoneNumber, purpose);
        
        if (optionalOtp.isEmpty()) {
            return false;
        }

        OtpVerification verification = optionalOtp.get();

        // Check if already consumed
        if (verification.getConsumed()) {
            return false;
        }

        // Check if expired
        if (Instant.now().isAfter(verification.getExpiresAt())) {
            otpVerificationRepository.delete(verification);
            return false;
        }

        // Check max attempts
        if (verification.getAttempts() >= smsProperties.getMaxAttempts()) {
            otpVerificationRepository.delete(verification);
            return false;
        }

        // Verify OTP
        if (!passwordEncoder.matches(otp, verification.getOtpHash())) {
            verification.setAttempts(verification.getAttempts() + 1);
            otpVerificationRepository.save(verification);
            return false;
        }

        // Mark as consumed and delete
        verification.setConsumed(true);
        otpVerificationRepository.save(verification);
        otpVerificationRepository.delete(verification);
        return true;
    }

    @Transactional
    public void sendOtp(String phoneNumber, String purpose) {
        Instant now = Instant.now();
        
        Optional<OtpVerification> existingOtp = otpVerificationRepository.findByPhoneNumberAndPurpose(phoneNumber, purpose);
        
        // Check resend limit and window
        if (existingOtp.isPresent()) {
            OtpVerification existing = existingOtp.get();
            
            // Check if within resend window
            long secondsSinceCreation = now.getEpochSecond() - existing.getCreatedAt().getEpochSecond();
            if (secondsSinceCreation < smsProperties.getResendWindowSeconds()) {
                log.info("Resend attempt too soon for {}", phoneNumber);
                return;
            }
            
            // Check resend limit
            if (existing.getResendCount() >= smsProperties.getResendLimit()) {
                log.warn("Resend limit reached for {}", phoneNumber);
                return;
            }
            
            existing.setResendCount(existing.getResendCount() + 1);
            otpVerificationRepository.delete(existing);
        }

        // Generate OTP
        String otp = generateOtp();
        String otpHash = hashOtp(otp);

        // Create new OTP verification
        OtpVerification verification = OtpVerification.builder()
            .phoneNumber(phoneNumber)
            .purpose(purpose)
            .otpHash(otpHash)
            .attempts(0)
            .createdAt(now)
            .expiresAt(now.plusSeconds(smsProperties.getOtpExpirationMinutes() * 60L))
            .consumed(false)
            .resendCount(existingOtp.map(OtpVerification::getResendCount).orElse(0) + 1)
            .build();

        // Save OTP (outside of SMS sending)
        otpVerificationRepository.save(verification);

        // Send SMS (outside transaction context ideally, but kept simple here)
        boolean sent = smsProvider.sendOtp(phoneNumber, otp);
        
        if (!sent) {
            log.error("Failed to send SMS to {}", phoneNumber);
        }
    }

    private String generateOtp() {
        BytesKeyGenerator keyGenerator = KeyGenerators.secureRandom(smsProperties.getOtpLength());
        byte[] keyBytes = keyGenerator.generateKey();
        
        // Convert to numeric OTP
        StringBuilder otp = new StringBuilder();
        for (byte b : keyBytes) {
            otp.append(Math.abs(b % 10));
        }
        return otp.toString();
    }

    private String hashOtp(String otp) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(otp.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("Error hashing OTP", e);
        }
    }
}
