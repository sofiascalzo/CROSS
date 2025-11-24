package it.unipi.cross.client;

import it.unipi.cross.common.ConfigReader;
import it.unipi.cross.common.ResponseFormatter;
import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Scanner;

// Client Entry Point: Manages TCP connection and starts the UDP listener thread.
public class ClientMain {
    
    // Configuration read from client_config.txt [29]
    private static String SERVER_HOST = "localhost";
    private static int SERVER_TCP_PORT = 40001;
    private static int CLIENT_UDP_PORT = 50000;
    
    public static void main(String[] args) {
        // Read configuration from file
        Map<String, String> config = ConfigReader.readConfig("config/client_config.txt");
        SERVER_HOST = ConfigReader.getConfig(config, "SERVER_HOST", SERVER_HOST);
        SERVER_TCP_PORT = ConfigReader.getConfigInt(config, "SERVER_TCP_PORT", SERVER_TCP_PORT);
        CLIENT_UDP_PORT = ConfigReader.getConfigInt(config, "CLIENT_UDP_PORT", CLIENT_UDP_PORT);
        
        // Allow command-line argument to override UDP port (for multiple clients)
        if (args.length > 0) {
            try {
                CLIENT_UDP_PORT = Integer.parseInt(args[0]);
                System.out.println("UDP port overridden from command line: " + CLIENT_UDP_PORT);
            } catch (NumberFormatException e) {
                System.err.println("Invalid UDP port argument: " + args[0]);
            }
        }

        NotificationListener listener = new NotificationListener(CLIENT_UDP_PORT);
        Thread udpThread = new Thread(listener);
        udpThread.start(); // Start the asynchronous listener [3]
        
        // Set the UDP port in CliParser so it knows which port to send in login requests
        CliParser.setClientUdpPort(CLIENT_UDP_PORT);
        
        System.out.println("CROSS Client started. Listening for notifications on UDP:" + CLIENT_UDP_PORT);
        
        try (Socket clientSocket = new Socket(SERVER_HOST, SERVER_TCP_PORT); // TCP connection [9]
             Scanner consoleIn = new Scanner(System.in);
             BufferedReader socketIn = new BufferedReader(new InputStreamReader(clientSocket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter socketOut = new PrintWriter(new OutputStreamWriter(clientSocket.getOutputStream(), StandardCharsets.UTF_8), true)) {
            
            System.out.println("Connected to Server via TCP: " + SERVER_HOST + ":" + SERVER_TCP_PORT);
            System.out.println("Ready to process commands (e.g., register username password)");
            
            String userInput;
            String responseJson;

            while (true) {
                System.out.print("> ");
                if (!consoleIn.hasNextLine()) break;
                userInput = consoleIn.nextLine();
                
                if (userInput.equalsIgnoreCase("exit")) break;

                // 1. Convert CLI input to mandatory JSON request format [5]
                String requestJson = CliParser.convertCliToJson(userInput);
                
                if (requestJson == null) {
                    continue;
                }
                
                // 2. Send request to server
                socketOut.println(requestJson);
                
                // 3. Receive and display synchronous response
                if ((responseJson = socketIn.readLine()) != null) {
                    System.out.println("Server Response: " + ResponseFormatter.formatResponse(responseJson));
                    
                    // Check for successful logout (mandatory disconnection)
                    if (requestJson.contains("\"operation\":\"logout\"") && responseJson.contains("\"response\":100")) {
                        break;
                    }
                } else {
                    // Server closed connection unexpectedly
                    System.out.println("Server closed the connection.");
                    break;
                }
            }
        } catch (IOException e) {
            System.err.println("Communication error with server: " + e.getMessage());
        } finally {
            // Ensure UDP listener thread terminates when the main client process ends [41]
            listener.stopListening(); 
            try {
                // Wait for the thread to finish gracefully
                udpThread.join(2000); 
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            System.out.println("Client application terminated.");
        }
    }
}