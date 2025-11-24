package it.unipi.cross.common;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;

import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;

public class JsonUtils {
    // For file persistence and logging (pretty printing)
    private static final Gson GSON_PRETTY = new GsonBuilder().setPrettyPrinting().create();
    // For TCP communication (compact, single line - required for line-based protocol)
    private static final Gson GSON_COMPACT = new Gson();

    // --- Serialization Methods ---

    // Serializes any object into a JSON String (pretty format for files).
    public static String toJson(Object obj) {
        return GSON_PRETTY.toJson(obj);
    }

    // Creates a standard response JSON for the server's TCP reply [8] - MUST be single line for TCP line protocol.
    public static String createResponseJson(int responseCode, String message) {
        JsonObject response = new JsonObject();
        response.addProperty("response", responseCode);
        response.addProperty("errorMessage", message);
        return GSON_COMPACT.toJson(response);
    }
    
    // Creates a notification JSON for the server's UDP notification [2] - MUST be single line for UDP.
    public static String createNotificationJson(List<Trade> closedTrades) {
        JsonObject notification = new JsonObject();
        notification.addProperty("notification", "closedTrades");
        
        JsonArray tradesArray = new JsonArray();
        for (Trade trade : closedTrades) {
            // NOTE: Gson will serialize the Trade object automatically
            tradesArray.add(GSON_COMPACT.toJsonTree(trade));
        }
        notification.add("trades", tradesArray);
        return GSON_COMPACT.toJson(notification);
    }

    // --- Deserialization Methods ---

    // Parses a JSON string (request from client) into a generic Map.
    public static Map<String, Object> parseRequest(String jsonString) {
        Type mapType = new TypeToken<Map<String, Object>>() {}.getType();
        return GSON_COMPACT.fromJson(jsonString, mapType);
    }

    // Parse users map from JSON (if used by the project)
    public static Map<String, User> parseUsers(String jsonString) {
        Type mapType = new TypeToken<Map<String, User>>() {}.getType();
        return GSON_PRETTY.fromJson(jsonString, mapType);
    }

    // Parse list of trades from JSON history
    public static List<Trade> parseTrades(String jsonString) {
        Type listType = new TypeToken<List<Trade>>() {}.getType();
        return GSON_PRETTY.fromJson(jsonString, listType);
    }

    // Create a history JSON from a per-day summary structure (single-line for TCP transmission)
    public static String createHistoryJson(List<Map<String, Object>> dailySummary) {
        JsonObject root = new JsonObject();
        JsonArray arr = new JsonArray();
        for (Map<String, Object> day : dailySummary) {
            JsonObject jo = new JsonObject();
            jo.addProperty("day", day.get("day").toString());
            jo.addProperty("open", ((Number) day.get("open")).longValue());
            jo.addProperty("close", ((Number) day.get("close")).longValue());
            jo.addProperty("max", ((Number) day.get("max")).longValue());
            jo.addProperty("min", ((Number) day.get("min")).longValue());
            arr.add(jo);
        }
        root.add("history", arr);
        return GSON_COMPACT.toJson(root);
    }

    // Reads persisted data (e.g., historical trades) from a file.
    public static <T> T readData(String filename, Class<T> classOfT) throws IOException {
        try (FileReader reader = new FileReader(filename)) {
            return GSON_PRETTY.fromJson(reader, classOfT);
        }
    }
    
    // Writes persisted data (e.g., registered users) to a file.
    public static void writeData(String filename, Object data) throws IOException {
        try (FileWriter writer = new FileWriter(filename)) {
            GSON_PRETTY.toJson(data, writer);
        }
    }
}
