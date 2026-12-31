package com.encore.team2.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.URI;
import org.junit.jupiter.api.Test;

class FastApiPropertiesTest {

    @Test
    void defaultsToSameHost() {
        assertEquals(URI.create("http://127.0.0.1:8000"), of(null).baseUrl());
    }

    @Test
    void httpIsAllowedOnlyForPrivateAddresses() {
        of("http://192.168.0.10:8000");
        of("http://100.100.1.2:8000");
        of("https://ai.example.com");
        assertThrows(IllegalArgumentException.class, () -> of("http://ai.example.com"));
        assertThrows(IllegalArgumentException.class, () -> of("http://8.8.8.8:8000"));
        assertThrows(IllegalArgumentException.class, () -> of("http://10.example.com"));
    }

    @Test
    void tokenIsNotPrinted() {
        FastApiProperties properties = new FastApiProperties(null, "test-token-value", null, null);
        assertFalse(properties.toString().contains("test-token-value"));
    }

    private FastApiProperties of(String url) {
        return new FastApiProperties(url == null ? null : URI.create(url), "", null, null);
    }
}
