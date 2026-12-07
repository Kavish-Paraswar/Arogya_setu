package com.arogya.rural.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceSecretTest {

    @Test
    void defaultSecretFailsWhenStrongSecretsAreRequired() {
        assertThatThrownBy(() -> new JwtService(JwtService.DEFAULT_DEVELOPMENT_SECRET, 1000L, true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    void defaultSecretOnlyWarnsByDefault() {
        assertThatCode(() -> new JwtService(JwtService.DEFAULT_DEVELOPMENT_SECRET, 1000L, false)).doesNotThrowAnyException();
    }

    @Test
    void customSecretIsAcceptedWhenRequired() {
        assertThatCode(() -> new JwtService("a-long-random-production-secret-value", 1000L, true)).doesNotThrowAnyException();
    }
}
