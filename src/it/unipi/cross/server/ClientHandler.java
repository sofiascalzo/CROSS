package it.unipi.cross.server;

import it.unipi.cross.common.JsonUtils;
import java.io.*;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;

// Runnable task handling a single, persistent TCP connection from a client.
public class ClientHandler implements Runnable {
    private final Socket clientSocket;
    private final OrderBookManager manager;
    private String currentUsername = null; 

    public ClientHandler(Socket socket, OrderBookManager manager) {
        this.clientSocket = socket;
        this.manager = manager;
    }

    @Override
    public void run() {
        System.out.println("Handler started for connection from: " + clientSocket.getInetAddress().getHostAddress());

        try (BufferedReader in = new BufferedReader(new InputStreamReader(clientSocket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter out = new PrintWriter(new OutputStreamWriter(clientSocket.getOutputStream(), StandardCharsets.UTF_8), true)) // Auto-flush = true
        {
            String clientRequest;
            // The connection is persistent and waits for commands until logout or disconnect [9]
            while ((clientRequest = in.readLine()) != null) {
                String response = handleRequest(clientRequest);
                out.println(response);

                // If logout or disconnection occurs, exit loop
                if (currentUsername == null) {
                    // user has logged out
                    break;
                }
            }
        } catch (IOException e) {
            // Connection interruption or I/O error handling [16]
            System.err.println("Connection interrupted for " + (currentUsername != null ? currentUsername : "unknown user") + ": " + e.getMessage());
        } finally {
            // Ensure implicit logout on disconnection
            if (currentUsername != null) {
                manager.logout(currentUsername); 
            }
            try {
                clientSocket.close();
            } catch (IOException e) { /* Ignore */ }
            System.out.println("Handler finished for " + (currentUsername != null ? currentUsername : clientSocket.getInetAddress().getHostAddress()));
        }
    }

    // Parses JSON request and executes the corresponding manager operation.
    private String handleRequest(String requestJson) {
        try {
            Map<String, Object> request = JsonUtils.parseRequest(requestJson);
            String operation = (String) request.get("operation");
            @SuppressWarnings("unchecked")
            Map<String, Object> values = (Map<String, Object>) request.get("values");

            switch (operation) {
                case "register": {
                    String username = (String) values.get("username");
                    String password = (String) values.get("password");
                    return manager.registerUser(username, password);
                }

                case "login": {
                    String u = (String) values.get("username");
                    String p = (String) values.get("password");
                    // Allow client to optionally provide udpPort inside the values
                    int udpPort = values.containsKey("udpPort") ? ((Number) values.get("udpPort")).intValue() : 50000;
                    InetAddress addr = clientSocket.getInetAddress();
                    String response = manager.login(u, p, addr, udpPort);
                    if (response.contains("\"response\":100")) {
                        this.currentUsername = u;
                    }
                    return response;
                }

                case "logout": {
                    if (currentUsername == null) return JsonUtils.createResponseJson(101, "User not logged in.");
                    String response = manager.logout(currentUsername);
                    currentUsername = null;
                    return response;
                }

                case "insertLimitOrder": {
                    if (currentUsername == null) return JsonUtils.createResponseJson(101, "User not logged in.");
                    String type = (String) values.get("type");
                    long size = ((Number) values.get("size")).longValue();
                    long price = ((Number) values.get("price")).longValue();
                    long orderId = manager.insertLimitOrder(currentUsername, size, type, price);
                    return JsonUtils.createResponseJson(orderId != -1 ? 100 : 103, orderId != -1 ? String.valueOf(orderId) : "Error submitting order.");
                }

                case "insertMarketOrder": {
                    if (currentUsername == null) return JsonUtils.createResponseJson(101, "User not logged in.");
                    String type = (String) values.get("type");
                    long size = ((Number) values.get("size")).longValue();
                    long orderId = manager.insertMarketOrder(currentUsername, size, type);
                    return JsonUtils.createResponseJson(orderId != -1 ? 100 : 103, orderId != -1 ? String.valueOf(orderId) : "Error submitting market order.");
                }

                case "insertStopOrder": {
                    if (currentUsername == null) return JsonUtils.createResponseJson(101, "User not logged in.");
                    String type = (String) values.get("type");
                    long size = ((Number) values.get("size")).longValue();
                    long stopPrice = ((Number) values.get("stopPrice")).longValue();
                    long orderId = manager.insertStopOrder(currentUsername, size, type, stopPrice);
                    return JsonUtils.createResponseJson(orderId != -1 ? 100 : 103, orderId != -1 ? String.valueOf(orderId) : "Error submitting stop order.");
                }

                case "cancelOrder": {
                    if (currentUsername == null) return JsonUtils.createResponseJson(101, "User not logged in.");
                    long orderId = ((Number) values.get("orderId")).longValue();
                    boolean ok = manager.cancelOrder(currentUsername, orderId);
                    return JsonUtils.createResponseJson(ok ? 100 : 104, ok ? "Order cancelled." : "Unable to cancel order.");
                }

                case "getPriceHistory": {
                    String month = (String) values.get("month"); // expected format: MM
                    String hist = manager.getPriceLimitHistory(month);
                    return hist;
                }

                default:
                    return JsonUtils.createResponseJson(103, "Unknown operation.");
            }
        } catch (Exception e) {
            return JsonUtils.createResponseJson(103, "Error parsing request or executing command: " + e.getMessage());
        }
    }
}
