package com.ratchet.reservation.config;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InternalTokenFilterTest {

    @ParameterizedTest
    @ValueSource(strings = {"", "  "})
    void refusesToStartWithoutAToken(String token) {
        assertThatThrownBy(() -> new InternalTokenFilter(token))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("INTERNAL_AUTH_TOKEN");
    }
}
