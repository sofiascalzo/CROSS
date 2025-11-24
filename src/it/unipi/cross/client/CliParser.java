package it.unipi.cross.client;

// Utility class to parse CLI commands into the mandatory JSON format.
public class CliParser {
    // Static field to store the client's UDP port (set by ClientMain)
    private static int clientUdpPort = 50000;

    public static void setClientUdpPort(int port) {
        clientUdpPort = port;
    }

    public static String convertCliToJson(String cliInput) {
        if (cliInput == null || cliInput.trim().isEmpty()) return null;

        String[] parts = cliInput.trim().split("\\s+");
        String operation = parts[0].toLowerCase();

        try {
            switch (operation) {
                case "register":
                    // Format: register username password
                    if (parts.length == 3) {
                        return String.format(
                            "{\"operation\": \"register\", \"values\": { \"username\": \"%s\", \"password\": \"%s\" } }",
                            parts[1], parts[2]
                        );  
                    }
                    printUsage("register");
                    return null;

                case "login":
                    // Format: login username password [udpPort]
                    if (parts.length == 3) {
                        // ALWAYS include the client's UDP port with login
                        return String.format(
                            "{\"operation\": \"login\", \"values\": { \"username\": \"%s\", \"password\": \"%s\", \"udpPort\": %d } }",
                            parts[1], parts[2], clientUdpPort
                        );  
                    } else if (parts.length == 4) {
                        // UDP port explicitly provided
                        return String.format(
                            "{\"operation\": \"login\", \"values\": { \"username\": \"%s\", \"password\": \"%s\", \"udpPort\": %s } }",
                            parts[1], parts[2], parts[3]
                        );
                    }
                    printUsage("login");
                    return null;

                case "insertlimitorder":
                    // Format: insertlimitorder type size price
                    if (parts.length == 4) {
                        return String.format(
                            "{\"operation\": \"insertLimitOrder\", \"values\": { \"type\": \"%s\", \"size\": %s, \"price\": %s } }",
                            parts[1], parts[2], parts[3]
                        );  
                    }
                    printUsage("insertLimitOrder");
                    return null;

                case "insertmarketorder":
                    // Format: insertmarketorder type size
                    if (parts.length == 3) {
                        return String.format(
                            "{\"operation\": \"insertMarketOrder\", \"values\": { \"type\": \"%s\", \"size\": %s } }",
                            parts[1], parts[2]
                        );  
                    }
                    printUsage("insertMarketOrder");
                    return null;

                case "insertstoporder":
                    // Format: insertstoporder type size stopPrice
                    if (parts.length == 4) {
                        return String.format(
                            "{\"operation\": \"insertStopOrder\", \"values\": { \"type\": \"%s\", \"size\": %s, \"stopPrice\": %s } }",
                            parts[1], parts[2], parts[3]
                        );  
                    }
                    printUsage("insertStopOrder");
                    return null;

                case "cancelorder":
                    // Format: cancelorder orderId
                    if (parts.length == 2) {
                        return String.format(
                            "{\"operation\": \"cancelOrder\", \"values\": { \"orderId\": %s } }",
                            parts[1]
                        );  
                    }
                    printUsage("cancelOrder");
                    return null;

                case "getpricehistory":
                    // Format: getpricehistory MM
                    if (parts.length == 2) {
                        return String.format(
                            "{\"operation\": \"getPriceHistory\", \"values\": { \"month\": \"%s\" } }",
                            parts[1]
                        );  
                    }
                    printUsage("getPriceHistory");
                    return null;

                case "logout":
                    return "{\"operation\": \"logout\", \"values\": {} }";
                
                default:
                    System.out.println("Unknown command: " + operation);
                    printAllUsage();
                    return null;
            }
        } catch (Exception e) {
            System.out.println("Error parsing command: " + e.getMessage());
        }

        return null;
    }
    
    private static void printUsage(String command) {
        switch (command.toLowerCase()) {
            case "register":
                System.out.println("Usage: register <username> <password>");
                break;
            case "login":
                System.out.println("Usage: login <username> <password> [udpPort]");
                break;
            case "insertlimitorder":
                System.out.println("Usage: insertLimitOrder <type> <size> <price>");
                System.out.println("  type: bid or ask");
                System.out.println("  size: quantity (integer)");
                System.out.println("  price: limit price (integer)");
                break;
            case "insertmarketorder":
                System.out.println("Usage: insertMarketOrder <type> <size>");
                System.out.println("  type: bid or ask");
                System.out.println("  size: quantity (integer)");
                break;
            case "insertstoporder":
                System.out.println("Usage: insertStopOrder <type> <size> <stopPrice>");
                System.out.println("  type: bid or ask");
                System.out.println("  size: quantity (integer)");
                System.out.println("  stopPrice: trigger price (integer)");
                break;
            case "cancelorder":
                System.out.println("Usage: cancelOrder <orderId>");
                System.out.println("  orderId: order identifier (integer)");
                break;
            case "getpricehistory":
                System.out.println("Usage: getPriceHistory <month>");
                System.out.println("  month: MM format (01-12)");
                break;
        }
    }
    
    private static void printAllUsage() {
        System.out.println("\nAvailable commands:");
        System.out.println("  register <username> <password>");
        System.out.println("  login <username> <password> [udpPort]");
        System.out.println("  insertLimitOrder <type> <size> <price>");
        System.out.println("  insertMarketOrder <type> <size>");
        System.out.println("  insertStopOrder <type> <size> <stopPrice>");
        System.out.println("  cancelOrder <orderId>");
        System.out.println("  getPriceHistory <month>");
        System.out.println("  logout");
        System.out.println("  exit");
    }
}
