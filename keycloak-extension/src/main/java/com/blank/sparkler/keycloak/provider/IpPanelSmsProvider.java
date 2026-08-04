package com.blank.sparkler.keycloak.provider;

import org.keycloak.models.KeycloakContext;
import org.keycloak.services.sms.SpiSmsProvider;
import org.keycloak.services.sms.SpiSmsProviderFactory;
import org.keycloak.component.ComponentModel;
import org.keycloak.provider.ProviderConfigProperty;
import org.keycloak.provider.ProviderConfigurationBuilder;

import java.util.List;

public class IpPanelSmsProvider implements SpiSmsProvider {

    private final KeycloakContext context;
    private final ComponentModel model;

    public IpPanelSmsProvider(KeycloakContext context, ComponentModel model) {
        this.context = context;
        this.model = model;
    }

    @Override
    public boolean send(String phoneNumber, String message) {
        String apiKey = model.getConfig().getFirst("apiKey");
        String senderNumber = model.getConfig().getFirst("senderNumber");
        String patternCode = model.getConfig().getFirst("patternCode");

        if (apiKey == null || senderNumber == null || patternCode == null) {
            return false;
        }

        try {
            // Extract OTP from message (assuming message format is "Your OTP is: 123456")
            String otp = extractOtp(message);
            
            if (otp == null) {
                return false;
            }

            // IPPanel REST API call
            java.net.http.HttpClient client = java.net.http.HttpClient.newHttpClient();
            
            String jsonBody = String.format(
                "{\"pattern_code\":\"%s\",\"to\":[\"%s\"],\"data\":{\"otp\":\"%s\"}}",
                patternCode, phoneNumber, otp
            );

            java.net.http.HttpRequest request = java.net.http.HttpRequest.newBuilder()
                .uri(java.net.URI.create("https://api.ippanel.com/api/v1/messages/send"))
                .header("Authorization", "accesskey " + apiKey)
                .header("Content-Type", "application/json")
                .POST(java.net.http.HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();

            java.net.http.HttpResponse<String> response = client.send(request, 
                java.net.http.HttpResponse.BodyHandlers.ofString());

            return response.statusCode() == 200 && response.body().contains("message_id");

        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public void close() {
        // No resources to close
    }

    private String extractOtp(String message) {
        // Extract 4-8 digit OTP from message
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("\\b\\d{4,8}\\b");
        java.util.regex.Matcher matcher = pattern.matcher(message);
        if (matcher.find()) {
            return matcher.group();
        }
        return null;
    }
}
