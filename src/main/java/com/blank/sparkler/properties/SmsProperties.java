package com.blank.sparkler.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

@Data
@Validated
@ConfigurationProperties(prefix = "app.sms")
public class SmsProperties {

    @NotBlank
    private String provider;

    @NotBlank
    private String ippanelApiKey;

    @NotBlank
    private String ippanelSenderNumber;

    @NotBlank
    private String ippanelPatternCode;

    @NotBlank
    @Pattern(regexp = "^09\\d{9}$", message = "IPPanel sender number must be a valid Iranian phone number")
    private String ippanelAdminPhone;

    @NotNull
    @Min(4)
    private Integer otpLength;

    @NotNull
    @Min(1)
    private Integer otpExpirationMinutes;

    @NotNull
    @Min(1)
    private Integer maxAttempts;

    @NotNull
    @Min(1)
    private Integer resendLimit;

    @NotNull
    @Min(1)
    private Integer resendWindowSeconds;
}
