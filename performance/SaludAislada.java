import com.epiis.apistore.controller.GeneralController;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;

public class SaludAislada {
    public static void main(String[] args) throws Exception {
        var controller = new GeneralController();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", Integer.parseInt(args[0])), 512);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/api/health", exchange -> {
            try (exchange) {
                if (!exchange.getRequestMethod().equals("GET") ||
                        !exchange.getRequestURI().toString().equals("/api/health")) {
                    exchange.sendResponseHeaders(404, -1);
                    return;
                }
                var status = controller.health().get("status");
                var body = ("{\"status\":\"" + status + "\"}").getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.getResponseHeaders().set("X-Lab", args[1]);
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
    }
}
