package com.hyrrapp.common.security;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class CompromisedPasswordCheckerTest {
    private HttpServer server;

    @AfterEach
    void stopServer() {
        if (server != null) server.stop(0);
    }

    @Test
    void sendsOnlyFiveHashCharactersAndFindsMatchingSuffix() throws Exception {
        String candidate = "correct horse battery staple";
        String hash = HexFormat.of().withUpperCase().formatHex(
                MessageDigest.getInstance("SHA-1").digest(candidate.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        AtomicReference<String> path = new AtomicReference<>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/range", exchange -> {
            path.set(exchange.getRequestURI().getRawPath());
            byte[] body = (hash.substring(5) + ":12\r\n0000000000000000000000000000000000000000:1\r\n")
                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();

        CompromisedPasswordChecker checker = new CompromisedPasswordChecker(HttpClient.newHttpClient(),
                "http://127.0.0.1:" + server.getAddress().getPort() + "/range/");

        assertTrue(checker.isCompromised(candidate));
        assertEquals("/range/" + hash.substring(0, 5), path.get());
        assertFalse(path.get().contains(candidate));
    }

    @Test
    void failsClosedWhenTheBlocklistDoesNotRespondSuccessfully() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/range", exchange -> {
            exchange.sendResponseHeaders(503, -1);
            exchange.close();
        });
        server.start();
        CompromisedPasswordChecker checker = new CompromisedPasswordChecker(HttpClient.newHttpClient(),
                "http://127.0.0.1:" + server.getAddress().getPort() + "/range/");

        assertThrows(IllegalStateException.class, () -> checker.isCompromised("valid long password"));
    }
}
