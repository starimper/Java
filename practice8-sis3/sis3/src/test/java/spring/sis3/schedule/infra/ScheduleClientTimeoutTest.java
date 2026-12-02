package spring.sis3.schedule.infra;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import spring.sis3.schedule.domain.ScheduleUnavailableException;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScheduleClientTimeoutTest {

    private static final long REMOTE_DELAY_MS = 2_000;

    private HttpServer slowServer;
    private int port;

    @BeforeEach
    void startSlowServer() throws IOException {
        slowServer = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        slowServer.createContext("/schedules/", exchange -> {
            try {
                Thread.sleep(REMOTE_DELAY_MS);
                byte[] body = "{\"sessions\":[]}".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (IOException ignored) {

            } finally {
                exchange.close();
            }
        });

        slowServer.setExecutor(Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r);
            t.setDaemon(true);
            return t;
        }));
        slowServer.start();
        port = slowServer.getAddress().getPort();
    }

    @AfterEach
    void stopServer() {
        stopOnce();
    }

    private boolean stopped;

    private void stopOnce() {
        if (!stopped) {
            stopped = true;
            slowServer.stop(0);
        }
    }

    private RestScheduleProvider providerWithTimeouts(Duration connect, Duration read) {
        ScheduleProperties properties = new ScheduleProperties("http://localhost:" + port, connect, read);
        RestClient client = new ScheduleClientConfig().scheduleRestClient(RestClient.builder(), properties);
        return new RestScheduleProvider(client);
    }

    @Test
    void aSlowRemoteIsCutOffByTheReadTimeout() {
        RestScheduleProvider provider = providerWithTimeouts(Duration.ofMillis(500), Duration.ofMillis(300));

        long start = System.nanoTime();
        assertThrows(ScheduleUnavailableException.class, () -> provider.fetch("INFT3132"));
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        assertTrue(elapsedMs < REMOTE_DELAY_MS - 500, "took " + elapsedMs + " ms, the read timeout did not work");
    }

    @Test
    void aStoppedRemoteFailsFastWithoutHanging() {
        RestScheduleProvider provider = providerWithTimeouts(Duration.ofMillis(500), Duration.ofMillis(300));
        stopOnce();

        long start = System.nanoTime();
        assertThrows(ScheduleUnavailableException.class, () -> provider.fetch("INFT3132"));
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        assertTrue(elapsedMs < 1_500, "took " + elapsedMs + " ms");
    }
}
