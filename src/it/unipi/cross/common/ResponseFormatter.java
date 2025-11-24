package it.unipi.cross.common;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.Map;

public class ResponseFormatter {
    private static final Gson GSON = new Gson();
    
    private static final Map<Integer, String> ERROR_CODES = new HashMap<>();
    
    static {
        ERROR_CODES.put(100, "OK - Operation successful");
        ERROR_CODES.put(101, "INVALID - Invalid username/password or user not logged in");
        ERROR_CODES.put(102, "CONFLICT - Username already exists or user already logged in");
        ERROR_CODES.put(103, "ERROR - Error parsing request or executing command");
        ERROR_CODES.put(104, "NOT_FOUND - Order not found");
    }
    
    private static String getErrorDescription(int code) {
        return ERROR_CODES.getOrDefault(code, "UNKNOWN - Unknown error code");
    }
    
    public static String formatResponse(String responseJson) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = GSON.fromJson(responseJson, Map.class);
            Object responseCode = response.get("response");
            Object errorMessage = response.get("errorMessage");
            
            if (errorMessage != null && responseCode != null) {
                int code = ((Number) responseCode).intValue();
                String description = getErrorDescription(code);
                return "Response [" + code + " - " + description + "]: " + errorMessage;
            }
            
            Object notification = response.get("notification");
            if (notification != null) {
                return formatNotification(response);
            }
            
            Object history = response.get("history");
            if (history != null) {
                return "Price History: " + GSON.toJson(response, Map.class);
            }
            
            return responseJson;
        } catch (Exception e) {
            return responseJson;
        }
    }
    
    private static String formatNotification(Map<String, Object> response) {
        Object notification = response.get("notification");
        if ("closedTrades".equals(notification)) {
            return "Notification: Trades Closed\n" + GSON.toJson(response, Map.class);
        }
        return GSON.toJson(response, Map.class);
    }
}
