import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.LocalDate;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Faux services Utilisateurs / Voyages / Lieux / Paiements sur http://localhost:9000
 * Lancer (sans rien installer, Java suffit) :  java mock\MockServices.java
 */
public class MockServices {
    static final AtomicInteger paymentSeq = new AtomicInteger(100);

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(9000), 0);
        server.createContext("/", MockServices::handle);
        server.start();
        System.out.println("Mock services sur http://localhost:9000  (Ctrl+C pour arreter)");
    }

    static void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String method = ex.getRequestMethod();
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Matcher m;

        if (method.equals("GET") && (m = match("/api/users/(\\d+)", path)) != null) {
            int id = Integer.parseInt(m.group(1));
            if (id == 99) { send(ex, 404, "{\"error\":\"not found\"}"); return; }
            String status = id == 666 ? "BANNED" : "ACTIVE";
            send(ex, 200, "{\"id\":" + id + ",\"firstName\":\"User\",\"lastName\":\"" + id + "\","
                    + "\"email\":\"user" + id + "@esprit.tn\",\"role\":\"STUDENT\",\"status\":\"" + status + "\","
                    + "\"studentVerified\":" + (id != 5) + "}");
        } else if (method.equals("GET") && (m = match("/api/trips/(\\d+)", path)) != null) {
            int id = Integer.parseInt(m.group(1));
            if (id == 99) { send(ex, 404, "{\"error\":\"not found\"}"); return; }
            String status = id == 98 ? "CANCELLED" : "PLANNED";
            send(ex, 200, "{\"id\":" + id + ",\"title\":\"Sortie Zaghouan\",\"startDate\":\"" + LocalDate.now() + "\","
                    + "\"endDate\":\"" + LocalDate.now().plusDays(30) + "\",\"placeId\":1,\"status\":\"" + status + "\","
                    + "\"participantIds\":[1,2,3]}");
        } else if (method.equals("GET") && (m = match("/api/places/(\\d+)", path)) != null) {
            send(ex, 200, "{\"id\":" + m.group(1) + ",\"name\":\"Jebel Zaghouan\","
                    + "\"category\":\"Randonnée\",\"city\":\"Zaghouan\"}");
        } else if (method.equals("POST") && path.equals("/api/payments/hold")) {
            System.out.println("HOLD " + body);
            send(ex, 200, "{\"id\":" + paymentSeq.incrementAndGet() + ",\"status\":\"COMPLETED\"}");
        } else if (method.equals("POST") && (m = match("/api/payments/(\\d+)/deposit", path)) != null) {
            System.out.println("SETTLE " + m.group(1) + " " + body);
            send(ex, 200, "{\"id\":" + m.group(1) + ",\"status\":\"SETTLED\"}");
        } else {
            send(ex, 404, "{\"error\":\"unknown\"}");
        }
    }

    static Matcher match(String regex, String s) {
        Matcher m = Pattern.compile(regex).matcher(s);
        return m.matches() ? m : null;
    }

    static void send(HttpExchange ex, int code, String json) throws IOException {
        byte[] data = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(code, data.length);
        ex.getResponseBody().write(data);
        ex.close();
    }
}
