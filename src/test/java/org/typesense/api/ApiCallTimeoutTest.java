package org.typesense.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import okhttp3.OkHttpClient;
import org.junit.jupiter.api.Test;
import org.typesense.resources.Node;

import java.io.IOException;
import java.lang.reflect.Field;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApiCallTimeoutTest {

    @Test
    void preservesMillisecondTimeoutPrecision() throws Exception {
        List<Node> nodes = Collections.singletonList(new Node("http", "127.0.0.1", "8108"));
        Configuration cfg = new Configuration(
                nodes, Duration.ofMillis(250), Duration.ofMillis(1500), "xyz");
        ApiCall api = new ApiCall(cfg);

        Field field = ApiCall.class.getDeclaredField("client");
        field.setAccessible(true);
        OkHttpClient client = (OkHttpClient) field.get(api);

        assertEquals(250, client.connectTimeoutMillis());
        assertEquals(1500, client.readTimeoutMillis());
    }

    @Test
    void propagatesResponseBodyTimeoutWithoutRetryingAcceptedGet() throws Exception {
        AtomicInteger requests = new AtomicInteger();
        HttpServer server = startDelayedBodyServer(200, requests);
        try {
            ApiCall api = newApiCall(server);
            Exception error = assertThrows(Exception.class,
                    () -> api.get("/wait", null, String.class));

            assertTrue(error instanceof SocketTimeoutException,
                    "expected SocketTimeoutException but got " + error);
            assertEquals(1, requests.get(), "a 2xx response must not be retried");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void propagatesResponseBodyTimeoutWithoutRetryingAcceptedPost() throws Exception {
        AtomicInteger requests = new AtomicInteger();
        HttpServer server = startDelayedBodyServer(201, requests);
        try {
            ApiCall api = newApiCall(server);
            Exception error = assertThrows(Exception.class,
                    () -> api.post("/accepted", "{}", null, String.class));

            assertTrue(error instanceof SocketTimeoutException,
                    "expected SocketTimeoutException but got " + error);
            assertEquals(1, requests.get(), "a 201 response must not be retried");
        } finally {
            server.stop(0);
        }
    }

    private static ApiCall newApiCall(HttpServer server) {
        Node node = new Node("http", "127.0.0.1", String.valueOf(server.getAddress().getPort()));
        Configuration cfg = new Configuration(
                Collections.singletonList(node),
                Duration.ofSeconds(1),
                Duration.ofMillis(250),
                "xyz");
        cfg.numRetries = 2;
        cfg.retryInterval = Duration.ofMillis(10);
        return new ApiCall(cfg);
    }

    private static HttpServer startDelayedBodyServer(int status, AtomicInteger requests) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> handleDelayedBody(exchange, status, requests));
        server.start();
        return server;
    }

    private static void handleDelayedBody(HttpExchange exchange, int status, AtomicInteger requests)
            throws IOException {
        requests.incrementAndGet();
        try {
            exchange.getRequestBody().close();
        } catch (IOException ignored) {
            // The request body is irrelevant for this test.
        }
        byte[] body = "OK".getBytes();
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().flush();
        try {
            Thread.sleep(600);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        try {
            exchange.getResponseBody().write(body);
        } catch (IOException ignored) {
            // Expected when the client times out and closes the connection.
        } finally {
            exchange.close();
        }
    }
}
