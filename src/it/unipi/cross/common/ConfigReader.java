package it.unipi.cross.common;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

public class ConfigReader {
    
    public static Map<String, String> readConfig(String filePath) {
        Map<String, String> config = new HashMap<>();
        try {
            Files.lines(Paths.get(filePath))
                .filter(line -> !line.trim().isEmpty() && !line.trim().startsWith("#"))
                .forEach(line -> {
                    String[] parts = line.split("=", 2);
                    if (parts.length == 2) {
                        config.put(parts[0].trim(), parts[1].trim());
                    }
                });
        } catch (IOException e) {
            System.err.println("Unable to read config file: " + filePath + " (" + e.getMessage() + ")");
        }
        return config;
    }
    
    public static String getConfig(Map<String, String> config, String key, String defaultValue) {
        return config.getOrDefault(key, defaultValue);
    }
    
    public static int getConfigInt(Map<String, String> config, String key, int defaultValue) {
        String value = config.get(key);
        if (value != null) {
            try {
                return Integer.parseInt(value);
            } catch (NumberFormatException e) {
                System.err.println("Invalid integer for key '" + key + "': " + value);
            }
        }
        return defaultValue;
    }
}
