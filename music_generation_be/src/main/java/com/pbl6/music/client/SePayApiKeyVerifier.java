package com.pbl6.music.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Checks that a webhook call comes from SePay. Without a configured key every call is refused. */
@Component
public class SePayApiKeyVerifier {

    private static final String PREFIX = "Apikey ";

    private final String apiKey;

    public SePayApiKeyVerifier(@Value("${app.payment.sepay-api-key}") String apiKey) {
        this.apiKey = apiKey;
    }

    public boolean isValid(String authorizationHeader) {
        return !apiKey.isBlank() && authorizationHeader != null && MessageDigest.isEqual(
                (PREFIX + apiKey).getBytes(StandardCharsets.UTF_8),
                authorizationHeader.getBytes(StandardCharsets.UTF_8));
    }
}
