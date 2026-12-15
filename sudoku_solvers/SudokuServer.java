import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.BindException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.Executors;

/**
 * Lightweight Java HTTP Backend Server for the DSA Sudoku Solver.
 * Compatible with Java 8 and newer.
 *
 * Run with:
 *   javac SudokuSolverEngine.java SudokuServer.java
 *   java SudokuServer
 */
public class SudokuServer {

    private static final SudokuSolverEngine solver = new SudokuSolverEngine();

    public static void main(String[] args) throws IOException {
        int[] candidatePorts = {8080, 8081, 8082, 9000, 0};
        HttpServer server = null;
        int boundPort = -1;

        for (int port : candidatePorts) {
            try {
                HttpServer candidate = HttpServer.create(new InetSocketAddress(port), 0);
                server = candidate;
                boundPort = candidate.getAddress().getPort();
                break;
            } catch (BindException ignored) {
                // Try next available port if port is already in use
            }
        }

        if (server == null) {
            throw new IOException("Unable to bind HTTP server to any port.");
        }

        server.createContext("/api/sample", exchange -> {
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendOptions(exchange);
                return;
            }
            String json = "{"
                + "\"board\":" + SudokuSolverEngine.boardToJson(solver.samplePuzzle())
                + "}";
            sendJson(exchange, 200, json);
        });

        server.createContext("/api/validate", exchange -> {
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendOptions(exchange);
                return;
            }
            String body = readRequestBody(exchange.getRequestBody());
            int[][] board = SudokuSolverEngine.parseBoardFromJson(body);
            if (board == null) {
                sendJson(exchange, 400, "{\"valid\":false,\"message\":\"Invalid 9x9 board payload.\"}");
                return;
            }
            boolean valid = solver.isBoardValid(board);
            String msg = valid
                ? "Board is valid so far."
                : "Conflict detected: duplicate digit in a row, column, or 3x3 box.";
            sendJson(exchange, 200, "{\"valid\":" + valid + ",\"message\":\"" + msg + "\"}");
        });

        server.createContext("/api/solve", exchange -> {
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendOptions(exchange);
                return;
            }
            String body = readRequestBody(exchange.getRequestBody());
            int[][] board = SudokuSolverEngine.parseBoardFromJson(body);
            if (board == null) {
                sendJson(exchange, 400, "{\"solvable\":false,\"validInput\":false,\"message\":\"Invalid 9x9 board payload.\"}");
                return;
            }
            SudokuSolverEngine.SolveResult result = solver.solve(board);
            sendJson(exchange, 200, SudokuSolverEngine.resultToJson(result));
        });

        server.createContext("/", SudokuServer::serveStaticFile);

        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        System.out.println("DSA Sudoku Solver Server running at http://localhost:" + boundPort);
    }

    private static String readRequestBody(InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        int bytesRead;
        while ((bytesRead = in.read(chunk)) != -1) {
            buffer.write(chunk, 0, bytesRead);
        }
        return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
    }

    private static Path resolveFrontendRoot() {
        Path direct = Paths.get("frontend").toAbsolutePath().normalize();
        if (Files.isDirectory(direct)) {
            return direct;
        }
        Path parentFrontend = Paths.get("..", "frontend").toAbsolutePath().normalize();
        if (Files.isDirectory(parentFrontend)) {
            return parentFrontend;
        }
        return direct;
    }

    private static void serveStaticFile(HttpExchange exchange) throws IOException {
        String reqPath = exchange.getRequestURI().getPath();
        if (reqPath == null || reqPath.equals("/")) {
            reqPath = "/index.html";
        }

        Path frontendRoot = resolveFrontendRoot();
        Path resolved = frontendRoot.resolve(reqPath.substring(1)).normalize();

        if (!resolved.startsWith(frontendRoot) || !Files.exists(resolved) || Files.isDirectory(resolved)) {
            byte[] notFound = "404 Not Found".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(404, notFound.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(notFound);
            }
            return;
        }

        String contentType = guessContentType(resolved.toString());
        byte[] bytes = Files.readAllBytes(resolved);
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", contentType + "; charset=utf-8");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String guessContentType(String fileName) {
        if (fileName.endsWith(".html")) return "text/html";
        if (fileName.endsWith(".css")) return "text/css";
        if (fileName.endsWith(".js")) return "application/javascript";
        if (fileName.endsWith(".json")) return "application/json";
        return "application/octet-stream";
    }

    private static void sendOptions(HttpExchange exchange) throws IOException {
        Headers headers = exchange.getResponseHeaders();
        headers.set("Access-Control-Allow-Origin", "*");
        headers.set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        headers.set("Access-Control-Allow-Headers", "Content-Type");
        exchange.sendResponseHeaders(204, -1);
    }

    private static void sendJson(HttpExchange exchange, int statusCode, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", "application/json; charset=utf-8");
        headers.set("Access-Control-Allow-Origin", "*");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
