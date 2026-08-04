package com.blank.sparkler.keycloak.provider;

import org.keycloak.models.KeycloakContext;
import org.keycloak.services.sms.SpiSmsProviderFactory;
import org.keycloak.component.ComponentModel;
import org.keycloak.provider.ProviderConfigProperty;
import org.keycloak.provider.ProviderConfigurationBuilder;

import java.util.List;

public class IpPanelSmsProviderFactory implements SpiSmsProviderFactory<IpPanelSmsProvider> {

    public static final String PROVIDER_ID = "ippanel-sms";

    @Override
    public IpPanelSmsProvider create(KeycloakContext context, ComponentModel model) {
        return new IpPanelSmsProvider(context, model);
    }

    @Override
    public String getId() {
        return PROVIDER_ID;
    }

    @Override
    public String getHelpText() {
        return "IPPanel SMS Provider for sending OTP messages via Iranian SMS gateway.";
    }

    @Override
    public List<ProviderConfigProperty> getConfigProperties() {
        return ProviderConfigurationBuilder.create()
            .property()
            .name("apiKey")
            .label("API Key")
            .type(ProviderConfigProperty.STRING_TYPE)
            .helpText("Your IPPanel API access key")
            .add()
            .property()
            .name("senderNumber")
            .label("Sender Number")
            .type(ProviderConfigProperty.STRING_TYPE)
            .helpText("The sender number (e.g., 30005)")
            .add()
            .property()
            .name("patternCode")
            .label("Pattern Code")
            .type(ProviderConfigProperty.STRING_TYPE)
            .helpText("The pattern code configured in IPPanel for OTP messages")
            .add()
            .build();
    }
}
