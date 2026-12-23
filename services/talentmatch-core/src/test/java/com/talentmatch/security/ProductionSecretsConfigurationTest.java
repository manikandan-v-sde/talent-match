package com.talentmatch.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProductionSecretsConfigurationTest {

    @Test
    void acceptsSecretsWithTheRequiredMinimumLength() {
        assertDoesNotThrow(() -> new ProductionSecretsConfiguration(
                "0123456789abcdef0123456789abcdef",
                "abcdef0123456789abcdef0123456789"));
    }

    @Test
    void rejectsJwtSecretsThatAreTooShort() {
        assertThrows(IllegalStateException.class, () -> new ProductionSecretsConfiguration(
                "too-short", "abcdef0123456789abcdef0123456789"));
    }

    @Test
    void rejectsServiceTokensThatAreTooShort() {
        assertThrows(IllegalStateException.class, () -> new ProductionSecretsConfiguration(
                "0123456789abcdef0123456789abcdef", "too-short"));
    }
}
