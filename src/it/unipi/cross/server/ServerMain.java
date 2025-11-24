package it.unipi.cross.server;

import it.unipi.cross.common.ConfigReader;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

// Server Entry Point: Initializes pools and listens for TCP connections.
public class ServerMain {
    
    // Configuration read from server_config.txt (as required by the project) 
    private static int TCP_PORT = 40001; 
    private static int REQUEST_POOL_SIZE = 50;
    private static int NOTIFICATION_POOL_SIZE = 5;

    public static void main(String[] args) {
        // Read configuration from file
        Map<String, String> config = ConfigReader.readConfig("config/server_config.txt");
        TCP_PORT = ConfigReader.getConfigInt(config, "TCP_PORT", TCP_PORT);
        REQUEST_POOL_SIZE = ConfigReader.getConfigInt(config, "REQUEST_POOL_SIZE", REQUEST_POOL_SIZE);
        NOTIFICATION_POOL_SIZE = ConfigReader.getConfigInt(config, "NOTIFICATION_POOL_SIZE", NOTIFICATION_POOL_SIZE);
        
        System.out.println("Starting CROSS Server...");
        System.out.println("Configuration: TCP_PORT=" + TCP_PORT + ", REQUEST_POOL_SIZE=" + REQUEST_POOL_SIZE + ", NOTIFICATION_POOL_SIZE=" + NOTIFICATION_POOL_SIZE);

        // Pool for asynchronous UDP notifications 
        ExecutorService notificationPool = Executors.newFixedThreadPool(NOTIFICATION_POOL_SIZE);
        
        // Pool for synchronous client requests (TCP) 
        // FixedThreadPool is used for better control over resources for I/O bound tasks 
        ExecutorService requestPool = Executors.newFixedThreadPool(REQUEST_POOL_SIZE);
        
        // Initialize the centralized Monitor
        OrderBookManager manager = OrderBookManager.getInstance(notificationPool);
        
        // Start background tasks (e.g., checking stop orders, persistence)
        ScheduledExecutorService scheduler = startBackgroundTask(manager, requestPool);

        // Ensure scheduler is shutdown on JVM exit
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            scheduler.shutdownNow();
        }));
        
        // Start TCP Welcome Socket listener
        try (ServerSocket serverSocket = new ServerSocket(TCP_PORT)) {
            System.out.println("CROSS Server TCP active on port " + TCP_PORT);
            
            while (true) {
                Socket clientSocket = serverSocket.accept(); // Blocking call 
                System.out.println("New connection accepted from: " + clientSocket.getInetAddress().getHostAddress());

                // Submit the client connection task to the Request Pool
                Runnable handler = new ClientHandler(clientSocket, manager);
                requestPool.execute(handler); 
            }
        } catch (IOException e) {
            System.err.println("Fatal ServerSocket error: " + e.getMessage());
        } finally {
            // Terminate both pools gracefully 
            shutdownPools(requestPool, notificationPool);
            // Scheduler may still be running; stop it as well
            scheduler.shutdownNow();
        }
    }
    
    // Background task starter (e.g., Stop Order monitoring, Persistence)
    private static ScheduledExecutorService startBackgroundTask(OrderBookManager manager, ExecutorService requestPool) {
        // ScheduledExecutorService can be used here for periodic checks [34]
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        
        // Schedule periodic check for Stop Orders (e.g., every 5 seconds)
        scheduler.scheduleAtFixedRate(
            manager::checkStopOrders, 
            5, 5, TimeUnit.SECONDS
        );
        
        // Return the scheduler so caller can manage its lifecycle
        return scheduler;
    }

    private static void shutdownPools(ExecutorService... pools) {
        for (ExecutorService pool : pools) {
            pool.shutdown();
            try {
                if (!pool.awaitTermination(30, TimeUnit.SECONDS)) { // Wait up to 30 seconds 
                    pool.shutdownNow(); // Force shutdown
                }
            } catch (InterruptedException e) {
                pool.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }
}
