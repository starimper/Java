import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * A tiny stand-in for the external schedule service (Practice 6 demo). No Maven, no dependencies:
 *
 *   java tools/ScheduleStub.java            -> port 9090, answers at once
 *   java tools/ScheduleStub.java 9090 3000  -> every answer is delayed by 3000 ms (shows the read timeout)
 *
 * Stop it with Ctrl+C to show the fallback when the service is down.
 * GET /schedules/{courseCode}: 200 with sessions, or 404 for an unknown code.
 */
public class ScheduleStub {

    private static final Map<String, String> SCHEDULES = Map.of(
            "INFT3132", """
                    {"sessions":[
                      {"day":"MONDAY","start":"10:00","end":"11:50","room":"435"},
                      {"day":"WEDNESDAY","start":"14:00","end":"15:50","room":"Lab 3"}]}""",
            "INFT3101", """
                    {"sessions":[{"day":"TUESDAY","start":"09:00","end":"10:50","room":"112"}]}""");

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 9090;
        long delayMs = args.length > 1 ? Long.parseLong(args[1]) : 0;

        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/schedules/", exchange -> handle(exchange, delayMs));
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());   // requests do not queue behind a delayed one
        server.start();
        System.out.println("Schedule stub on http://localhost:" + port + "/schedules/{code}  (delay " + delayMs + " ms)");
    }

    private static void handle(HttpExchange exchange, long delayMs) throws IOException {
        try {
            if (delayMs > 0) {
                Thread.sleep(delayMs);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        String code = exchange.getRequestURI().getPath().substring("/schedules/".length());
        String body = SCHEDULES.get(code);
        int status = body == null ? 404 : 200;
        byte[] bytes = (body == null ? "{\"error\":\"no schedule\"}" : body).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        try {
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
        } catch (IOException ignored) {
            // the client gave up (read timeout): nothing to do
        } finally {
            exchange.close();
        }
        System.out.println("GET /schedules/" + code + " -> " + status);
    }
}
