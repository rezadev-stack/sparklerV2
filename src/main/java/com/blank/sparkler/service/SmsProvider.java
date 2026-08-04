package com.blank.sparkler.service;

public interface SmsProvider {
    boolean sendOtp(String phoneNumber, String otp);
}
