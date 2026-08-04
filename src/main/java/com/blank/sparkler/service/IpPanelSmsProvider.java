package com.blank.sparkler.service;

import com.blank.sparkler.properties.SmsProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
@RequiredArgsConstructor
@Slf4j
public class IpPanelSmsProvider implements SmsProvider {

    private final SmsProperties smsProperties;
    private final RestClient restClient;

    @Override
    public boolean sendOtp(String phoneNumber, String otp) {
        try {
            // IPPanel REST API for pattern-based SMS
            // POST https://api.ippanel.com/api/v1/messages/send
            // Body: {"pattern_code": "...", "to": ["..."], "data": {"otp": "..."}}
            
            IpPanelRequest request = new IpPanelRequest(
                smsProperties.getIppanelPatternCode(),
                new String[]{phoneNumber},
                new OtpData(otp)
            );

            var response = restClient.post()
                .uri("https://api.ippanel.com/api/v1/messages/send")
                .header("Authorization", "accesskey " + smsProperties.getIppanelApiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(IpPanelResponse.class);

            if (response != null && response.messageId() != null) {
                log.info("SMS sent successfully to {}", phoneNumber);
                return true;
            }

            log.warn("SMS sending failed for {}: {}", phoneNumber, response != null ? response.error() : "null response");
            return false;

        } catch (Exception e) {
            log.error("Error sending SMS to {}: {}", phoneNumber, e.getMessage());
            return false;
        }
    }

    private record IpPanelRequest(String pattern_code, String[] to, OtpData data) {}
    private record OtpData(String otp) {}
    private record IpPanelResponse(String messageId, String error) {}
}
