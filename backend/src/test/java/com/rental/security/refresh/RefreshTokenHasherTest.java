package com.rental.security.refresh;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;

class RefreshTokenHasherTest {

    @Test
    void producesDeterministic64CharHexHash() {
        assertThat(RefreshTokenHasher.hash("some-token"))
                .isEqualTo(RefreshTokenHasher.hash("some-token"))
                .hasSize(64);
    }

    @Test
    void neverReturnsTheRawToken() {
        String raw = "some-token";
        assertThat(RefreshTokenHasher.hash(raw)).isNotEqualTo(raw);
    }
}
