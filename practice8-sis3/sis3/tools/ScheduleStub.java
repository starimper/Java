import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;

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
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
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

        } finally {
            exchange.close();
        }
        System.out.println("GET /schedules/" + code + " -> " + status);
    }
}
