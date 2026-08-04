package com.blank.sparkler.repository;

import com.blank.sparkler.entity.OtpVerification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface OtpVerificationRepository extends JpaRepository<OtpVerification, String> {

    Optional<OtpVerification> findByPhoneNumberAndPurpose(String phoneNumber, String purpose);

    List<OtpVerification> findAllByExpiresAtBefore(Instant now);

    void deleteByPhoneNumberAndPurpose(String phoneNumber, String purpose);
}
