package com.talentmatch.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.nio.charset.StandardCharsets;

@Configuration(proxyBeanMethods = false)
@Profile("production")
public class ProductionSecretsConfiguration {

    public ProductionSecretsConfiguration(@Value("${talentmatch.jwt-secret}") String jwtSecret,
                                         @Value("${talentmatch.service-token}") String serviceToken) {
        AccessTokens.key(jwtSecret);
        if (serviceToken.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("SERVICE_TOKEN must be at least 32 bytes");
        }
    }
}
