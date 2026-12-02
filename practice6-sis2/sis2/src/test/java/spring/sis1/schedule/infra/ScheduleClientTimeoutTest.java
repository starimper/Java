package spring.sis1.schedule.infra;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import spring.sis1.schedule.domain.ScheduleUnavailableException;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The failure path for real (no mocks): a local HTTP server that answers too slowly, and one that is
 * not there at all. The RestClient is built by the production ScheduleClientConfig, so this proves
 * that the configured timeouts really cut the call off.
 */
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
                // the client already gave up
            } finally {
                exchange.close();
            }
        });
        // handlers run on daemon pool threads, so stop() never waits for a sleeping handler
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

        // the remote needs 2000 ms; with a 300 ms read timeout we must be back long before that
        assertTrue(elapsedMs < REMOTE_DELAY_MS - 500, "took " + elapsedMs + " ms, the read timeout did not work");
    }

    @Test
    void aStoppedRemoteFailsFastWithoutHanging() {
        RestScheduleProvider provider = providerWithTimeouts(Duration.ofMillis(500), Duration.ofMillis(300));
        stopOnce();                                           // nothing listens on the port any more

        long start = System.nanoTime();
        assertThrows(ScheduleUnavailableException.class, () -> provider.fetch("INFT3132"));
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        assertTrue(elapsedMs < 1_500, "took " + elapsedMs + " ms");
    }
}
