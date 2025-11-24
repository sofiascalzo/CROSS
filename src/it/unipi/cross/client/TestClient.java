package it.unipi.cross.client;

import it.unipi.cross.common.JsonUtils;
import java.io.*;
import java.net.Socket;
import java.util.Scanner;
import java.util.Map;

/**
 * Manual Testing Client - Maintains persistent TCP connection for testing
 * Allows sending commands one at a time while keeping the same session
 */
public class TestClient {
    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;
    private String currentUsername;

    public static void main(String[] args) throws Exception {
        TestClient client = new TestClient();
        client.connect("localhost", 40001);
        client.interactiveMode();
        client.disconnect();
    }

    private void connect(String host, int port) throws IOException {
        socket = new Socket(host, port);
        out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), "UTF-8"), true);
        in = new BufferedReader(new InputStreamReader(socket.getInputStream(), "UTF-8"));
        System.out.println("[✓] Connected to " + host + ":" + port);
    }

    private void interactiveMode() throws IOException {
        Scanner scanner = new Scanner(System.in);
        
        System.out.println("\n=== CROSS Trading System - Test Client ===");
        System.out.println("Enter JSON commands or use shortcuts:");
        System.out.println("  LOGIN username password [udpPort]");
        System.out.println("  BID size price");
        System.out.println("  ASK size price");
        System.out.println("  CANCEL orderId");
        System.out.println("  HISTORY mm");
        System.out.println("  LOGOUT");
        System.out.println("  Or send raw JSON\n");

        while (true) {
            System.out.print("> ");
            String input = scanner.nextLine().trim();
            
            if (input.isEmpty()) continue;
            if (input.equalsIgnoreCase("QUIT") || input.equalsIgnoreCase("EXIT")) break;

            String json = parseCommand(input);
            if (json == null) continue;

            sendRequest(json);
        }
        
        scanner.close();
    }

    private String parseCommand(String input) {
        String[] parts = input.split("\\s+");
        
        if (input.startsWith("{")) {
            return input; // Raw JSON
        }

        switch (parts[0].toUpperCase()) {
            case "LOGIN":
                if (parts.length < 3) {
                    System.out.println("Usage: LOGIN username password [udpPort]");
                    return null;
                }
                int udpPort = parts.length > 3 ? Integer.parseInt(parts[3]) : 50000;
                currentUsername = parts[1];
                return "{\"operation\":\"login\",\"values\":{\"username\":\"" + parts[1] + 
                       "\",\"password\":\"" + parts[2] + "\",\"udpPort\":" + udpPort + "}}";

            case "BID":
                if (parts.length < 3) {
                    System.out.println("Usage: BID size price");
                    return null;
                }
                return "{\"operation\":\"insertLimitOrder\",\"values\":{\"type\":\"bid\",\"size\":" +
                       parts[1] + ",\"price\":" + parts[2] + "}}";

            case "ASK":
                if (parts.length < 3) {
                    System.out.println("Usage: ASK size price");
                    return null;
                }
                return "{\"operation\":\"insertLimitOrder\",\"values\":{\"type\":\"ask\",\"size\":" +
                       parts[1] + ",\"price\":" + parts[2] + "}}";

            case "CANCEL":
                if (parts.length < 2) {
                    System.out.println("Usage: CANCEL orderId");
                    return null;
                }
                return "{\"operation\":\"cancelOrder\",\"values\":{\"orderId\":" + parts[1] + "}}";

            case "HISTORY":
                if (parts.length < 2) {
                    System.out.println("Usage: HISTORY mm");
                    return null;
                }
                return "{\"operation\":\"getPriceHistory\",\"values\":{\"MM\":" + parts[1] + "}}";

            case "LOGOUT":
                return "{\"operation\":\"logout\",\"values\":{}}";

            default:
                System.out.println("Unknown command: " + parts[0]);
                return null;
        }
    }

    private void sendRequest(String json) {
        out.println(json);
        try {
            String response = in.readLine();
            if (response != null) {
                System.out.println("[←] " + response);
            } else {
                System.out.println("[✗] Server closed connection");
            }
        } catch (IOException e) {
            System.out.println("[✗] Error reading response: " + e.getMessage());
        }
    }

    private void disconnect() throws IOException {
        if (socket != null) socket.close();
        System.out.println("[✓] Disconnected");
    }
}
