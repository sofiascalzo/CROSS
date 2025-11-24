package it.unipi.cross.server;

import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;

// implements best effort notifications via UDP

public class NotificationTask implements Runnable {
    private final InetAddress clientAddress;
    private final int clientUdpPort;
    private final String tradeDetailsJson;

    public NotificationTask(InetAddress address, int port, String tradeJson) {
        this.clientAddress = address;
        this.clientUdpPort = port;
        this.tradeDetailsJson = tradeJson;
    }

    @Override
    public void run() {
        try (DatagramSocket socket = new DatagramSocket()) {

            // 1. Convert json to bytes
            byte[] data = tradeDetailsJson.getBytes(StandardCharsets.UTF_8);
            
            // 2. Create DatagramPacket
            DatagramPacket packet = new DatagramPacket(data, data.length, clientAddress, clientUdpPort);
            
            
            // 3. Send the packet (non-blocking)
            socket.send(packet);
            System.out.printf("UDP Notification sent to %s:%d\n", clientAddress.getHostAddress(), clientUdpPort);
         } catch (SocketException e) {
            // Handle socket creation errors
            System.err.println("UDP Error: Could not create DatagramSocket.");
            e.printStackTrace();
        }  catch (IOException e) {
             // Handle transient network errors (packet loss is expected in best effort)
            System.err.println("Failed to send notification to " + clientAddress + ":" + clientUdpPort);
            e.printStackTrace();
        }
    }
}