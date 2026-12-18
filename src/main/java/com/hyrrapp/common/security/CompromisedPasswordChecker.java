package com.hyrrapp.common.security;

import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;

/** Privacy-preserving Have I Been Pwned range lookup. Only a five-hex SHA-1 prefix leaves this process. */
@Component
public class CompromisedPasswordChecker {
    private static final String RANGE_ENDPOINT = "https://api.pwnedpasswords.com/range/";
    private static final int MAX_RESPONSE_BYTES = 1_000_000;
    private final HttpClient client;
    private final String rangeEndpoint;

    public CompromisedPasswordChecker() {
        this(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2))
                .followRedirects(HttpClient.Redirect.NEVER).build(), RANGE_ENDPOINT);
    }

    CompromisedPasswordChecker(HttpClient client, String rangeEndpoint) {
        this.client = client;
        this.rangeEndpoint = rangeEndpoint;
    }

    public boolean isCompromised(String password) {
        if (password == null) throw new IllegalArgumentException("Password is required");
        String hash = sha1(password);
        String prefix = hash.substring(0, 5);
        String suffix = hash.substring(5);
        HttpRequest request = HttpRequest.newBuilder(URI.create(rangeEndpoint + prefix))
                .timeout(Duration.ofSeconds(3))
                .header("Add-Padding", "true")
                .header("User-Agent", "HirrApp-Password-Blocklist/1.0")
                .GET().build();
        try {
            HttpResponse<String> response = client.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.US_ASCII));
            if (response.statusCode() != 200 || response.body().length() > MAX_RESPONSE_BYTES) {
                throw new IllegalStateException("Password blocklist is temporarily unavailable");
            }
            return response.body().lines().anyMatch(line -> {
                int separator = line.indexOf(':');
                return separator > 0 && line.substring(0, separator).equalsIgnoreCase(suffix);
            });
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Password blocklist is temporarily unavailable", ex);
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("Password blocklist is temporarily unavailable", ex);
        }
    }

    private static String sha1(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-1").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().withUpperCase().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-1 is unavailable", impossible);
        }
    }
}
