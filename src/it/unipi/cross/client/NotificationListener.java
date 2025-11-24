package it.unipi.cross.client;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;

// Runnable task that continuously listens for asynchronous UDP notifications from the server.
public class NotificationListener implements Runnable {
    private final int localPort;
    // Volatile is critical for visibility to ensure the main thread can stop this thread [37]
    private volatile boolean running = true; 
    
    public NotificationListener(int port) {
        this.localPort = port;
    }
    
    public void stopListening() {
        running = false;
    }

    @Override
    public void run() {
        // Use try-with-resources to automatically close the DatagramSocket 
        try (DatagramSocket socket = new DatagramSocket(localPort)) {
            // Buffer size depends on maximum expected packet size (often 8192, but 1024 is safer for chatty services) 
            byte[] buffer = new byte[1024]; 
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);

            System.out.println("UDP Listener active on port " + localPort);
            
            while (running) {
                try {
                    // receive() is blocking 
                    socket.receive(packet); 
                    
                    // Convert received bytes to String, using length and offset for accuracy [40]
                    String notificationJson = new String(
                        packet.getData(), 
                        0, 
                        packet.getLength(), 
                        StandardCharsets.UTF_8
                    );
                    
                    // Output the notification clearly 
                    System.out.println("\n--- ASYNCHRONOUS NOTIFICATION (UDP) ---");
                    System.out.println(notificationJson);
                    System.out.print("> "); // Restore CLI prompt
                    
                } catch (SocketException e) {
                    // Expected exception when socket is closed externally (e.g., during stopListening)
                    if (running) {
                       System.err.println("UDP Socket error: " + e.getMessage());
                    }
                } catch (IOException e) {
                    System.err.println("UDP I/O Error: " + e.getMessage());
                }
            }
        } catch (SocketException e) {
            System.err.println("Failed to open DatagramSocket on port " + localPort);
        }
    }
}