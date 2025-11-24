package it.unipi.cross.server;

import it.unipi.cross.common.JsonUtils;
import it.unipi.cross.common.Order;
import it.unipi.cross.common.Trade;
import it.unipi.cross.common.User;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.*;

// Core server logic and shared resource management
public class OrderBookManager {

    private static final String USER_FILE = "data/UtentiRegistrati.json";
    private static final String HISTORY_FILE = "data/StoricoTrades.json";

    private final ConcurrentHashMap<String, User> registeredUsers;
    private final ConcurrentHashMap<Long, Order> activeOrders;
    private final ConcurrentHashMap<Long, Order> stopOrders;
    private final ConcurrentSkipListMap<Long, LinkedBlockingQueue<Order>> askBook;
    private final ConcurrentSkipListMap<Long, LinkedBlockingDeque<Order>> bidBook;
    private final ExecutorService notificationPool;

    private OrderBookManager(ExecutorService notificationPool) {
        this.notificationPool = notificationPool;
        this.registeredUsers = new ConcurrentHashMap<>();
        this.activeOrders = new ConcurrentHashMap<>();
        this.stopOrders = new ConcurrentHashMap<>();
        this.askBook = new ConcurrentSkipListMap<>();
        this.bidBook = new ConcurrentSkipListMap<>(Collections.reverseOrder());
        loadDataFromPersistence();
    }

    // Singleton
    public static synchronized OrderBookManager getInstance(ExecutorService notificationPool) {
        if (LazyHolder.INSTANCE == null) {
            LazyHolder.INSTANCE = new OrderBookManager(notificationPool);
        }
        return LazyHolder.INSTANCE;
    }

    private static class LazyHolder {
        private static OrderBookManager INSTANCE;
    }

    private void loadDataFromPersistence() {
        Path userPath = Paths.get(USER_FILE);
        if (Files.exists(userPath)) {
            try {
                String usersJson = Files.readString(userPath);
                if (usersJson != null && !usersJson.trim().isEmpty() && !usersJson.trim().equals("null")) {
                    Map<String, User> users = JsonUtils.parseUsers(usersJson);
                    if (users != null) registeredUsers.putAll(users);
                }
            } catch (IOException e) {
                System.err.println("Unable to read users file: " + e.getMessage());
            } catch (Exception e) {
                System.err.println("Error parsing users file: " + e.getMessage());
            }
        }
    }
    
    private void persistUsers() {
        try {
            JsonUtils.writeData(USER_FILE, registeredUsers);
        } catch (IOException e) {
            System.err.println("Unable to persist users to file: " + e.getMessage());
        }
    }
    

    // ---------------- User Management ----------------
    public String registerUser(String username, String password) {
        if (password == null || password.trim().isEmpty())
            return JsonUtils.createResponseJson(101, "Invalid password.");
        User newUser = new User(username, password);
        if (registeredUsers.putIfAbsent(username, newUser) != null)
            return JsonUtils.createResponseJson(102, "Username already registered.");
        persistUsers();
        return JsonUtils.createResponseJson(100, "Registration successful.");
    }

    public String login(String username, String password, InetAddress clientAddr, int clientUdpPort) {
        User user = registeredUsers.get(username);
        if (user == null || !user.checkPassword(password))
            return JsonUtils.createResponseJson(101, "Username/password mismatch.");
        if (user.isLogged())
            return JsonUtils.createResponseJson(102, "User already logged in.");
        user.setLogged(true);
        user.setClientUdpDetails(clientAddr, clientUdpPort);
        return JsonUtils.createResponseJson(100, "Login successful.");
    }

    public String logout(String username) {
        User user = registeredUsers.get(username);
        if (user != null && user.isLogged()) {
            user.setLogged(false);
            return JsonUtils.createResponseJson(100, "Logout successful.");
        }
        return JsonUtils.createResponseJson(101, "User not logged in.");
    }

    // ---------------- Order Insertion ----------------
    public long insertMarketOrder(String username, long size, String type) {
        if (size <= 0) return -1;
        Order marketOrder = new Order(username, type, size, 0L);
        processOrder(marketOrder);
        return marketOrder.getOrderId();
    }

    public long insertLimitOrder(String username, long size, String type, long priceLimit) {
        if (size <= 0 || priceLimit <= 0) return -1;
        Order limitOrder = new Order(username, type, size, priceLimit);
        processOrder(limitOrder);
        return limitOrder.getOrderId();
    }

    public long insertStopOrder(String username, long size, String type, long stopPrice) {
        if (size <= 0 || stopPrice <= 0) return -1;
        Order stopOrder = new Order(username, type, size, stopPrice);
        activeOrders.put(stopOrder.getOrderId(), stopOrder);
        stopOrders.put(stopOrder.getOrderId(), stopOrder);
        return stopOrder.getOrderId();
    }

    private OptionalLong getCurrentMarketPrice() {
    Path historyPath = Paths.get(HISTORY_FILE);
    if (!Files.exists(historyPath)) return OptionalLong.empty();

    try {
        String historyJson = Files.readString(historyPath);
        List<Trade> history = JsonUtils.parseTrades(historyJson);
        if (history != null && !history.isEmpty()) {
            Trade lastTrade = history.get(history.size() - 1);
            return OptionalLong.of(lastTrade.getPrice());
        }
    } catch (IOException e) {
        System.err.println("Unable to read history file for market price: " + e.getMessage());
    } catch (Throwable ignored) {}

    return OptionalLong.empty();
}


    // ---------------- Core Matching ----------------
    public void processOrder(Order incomingOrder) {
        List<Trade> trades = executeMatching(incomingOrder);
        notifyClosedTrades(trades);
        if (incomingOrder.getSize() > 0 && incomingOrder.getPriceLimit() > 0)
            placeInOrderBook(incomingOrder);
        activeOrders.put(incomingOrder.getOrderId(), incomingOrder);
    }

    protected List<Trade> executeMatching(Order incomingOrder) {
        List<Trade> closedTrades = new ArrayList<>();
        boolean incomingIsBid = "bid".equalsIgnoreCase(incomingOrder.getType());

        if (incomingIsBid) {
            Iterator<Map.Entry<Long, LinkedBlockingQueue<Order>>> it = askBook.entrySet().iterator();
            while (it.hasNext() && incomingOrder.getSize() > 0) {
                Map.Entry<Long, LinkedBlockingQueue<Order>> entry = it.next();
                long askPrice = entry.getKey();
                if (incomingOrder.getPriceLimit() > 0 && incomingOrder.getPriceLimit() < askPrice) break;
                LinkedBlockingQueue<Order> queue = entry.getValue();

                while (incomingOrder.getSize() > 0) {
                    Order resting = queue.peek();
                    if (resting == null) break;
                    long tradeSize = Math.min(incomingOrder.getSize(), resting.getSize());
                    long tradePrice = askPrice;
                    incomingOrder.decreaseSize(tradeSize);
                    resting.decreaseSize(tradeSize);
                    if (resting.getSize() == 0) {
                        queue.poll();
                        activeOrders.remove(resting.getOrderId());
                    }
                    // nella parte executeMatching

                    closedTrades.add(new Trade(
                        String.valueOf(incomingOrder.getOrderId()),   // converti long -> String
                        String.valueOf(resting.getOrderId()),
                        tradePrice,
                        tradeSize,
                        System.currentTimeMillis()
                    ));



                }
                if (queue.isEmpty()) it.remove();
            }
        } else {
            Iterator<Map.Entry<Long, LinkedBlockingDeque<Order>>> it = bidBook.entrySet().iterator();
            while (it.hasNext() && incomingOrder.getSize() > 0) {
                Map.Entry<Long, LinkedBlockingDeque<Order>> entry = it.next();
                long bidPrice = entry.getKey();
                if (incomingOrder.getPriceLimit() > 0 && incomingOrder.getPriceLimit() > bidPrice) break;
                LinkedBlockingDeque<Order> deque = entry.getValue();

                while (incomingOrder.getSize() > 0) {
                    Order resting = deque.peekFirst();
                    if (resting == null) break;
                    long tradeSize = Math.min(incomingOrder.getSize(), resting.getSize());
                    long tradePrice = bidPrice;
                    incomingOrder.decreaseSize(tradeSize);
                    resting.decreaseSize(tradeSize);
                    if (resting.getSize() == 0) {
                        deque.pollFirst();
                        activeOrders.remove(resting.getOrderId());
                    }
                    
                    closedTrades.add(new Trade(
                        String.valueOf(resting.getOrderId()),
                        String.valueOf(incomingOrder.getOrderId()),
                        tradePrice,
                        tradeSize,
                        System.currentTimeMillis()
                    ));
                }
                if (deque.isEmpty()) it.remove();
            }
        }
        return closedTrades;
    }

    protected void notifyClosedTrades(List<Trade> trades) {
        if (trades.isEmpty()) return;
        String notificationJson = JsonUtils.createNotificationJson(trades);
        for (User user : registeredUsers.values()) {
            if (user.isLogged() && user.getClientUdpAddress() != null) {
                notificationPool.execute(new NotificationTask(user.getClientUdpAddress(), user.getClientUdpPort(), notificationJson));
            }
        }
    }

    protected void placeInOrderBook(Order order) {
        if ("ask".equalsIgnoreCase(order.getType())) {
            askBook.computeIfAbsent(order.getPriceLimit(), k -> new LinkedBlockingQueue<>()).add(order);
        } else {
            bidBook.computeIfAbsent(order.getPriceLimit(), k -> new LinkedBlockingDeque<>()).addLast(order);
        }
    }

    // ---------------- Stop Orders ----------------
    public void checkStopOrders() {
        long currentPrice = getCurrentMarketPrice().orElse(-1L);
        if (currentPrice < 0) return;

        List<Order> toTrigger = new ArrayList<>();
        for (Order o : stopOrders.values()) {
            if ("bid".equalsIgnoreCase(o.getType()) && currentPrice >= o.getPriceLimit()) toTrigger.add(o);
            else if ("ask".equalsIgnoreCase(o.getType()) && currentPrice <= o.getPriceLimit()) toTrigger.add(o);
        }

        for (Order stopOrder : toTrigger) {
            activeOrders.remove(stopOrder.getOrderId());
            stopOrders.remove(stopOrder.getOrderId());
            Order market = new Order(stopOrder.getUsername(), stopOrder.getType(), stopOrder.getSize(), 0L);
            processOrder(market);
        }
    }

        private void loadUsersFromFile() {
            Path userPath = Paths.get(USER_FILE);
            if (Files.exists(userPath)) {
                try {
                    String usersJson = Files.readString(userPath);
                    Map<String, User> users = JsonUtils.parseUsers(usersJson);
                    if (users != null) registeredUsers.putAll(users);
                } catch (IOException e) {
                    System.err.println("Unable to read users file: " + e.getMessage());
                } catch (Throwable ignored) {}
            }
        }


    // ---------------- Cancel Order ----------------
    public boolean cancelOrder(String username, long orderId) {
        Order ord = activeOrders.get(orderId);
        if (ord == null || !ord.getUsername().equals(username)) return false;
        activeOrders.remove(orderId);
        stopOrders.remove(orderId);

        if (ord.getPriceLimit() > 0) {
            if ("ask".equalsIgnoreCase(ord.getType())) {
                LinkedBlockingQueue<Order> q = askBook.get(ord.getPriceLimit());
                if (q != null) {
                    q.removeIf(o -> o.getOrderId() == orderId);
                    if (q.isEmpty()) askBook.remove(ord.getPriceLimit());
                }
            } else {
                LinkedBlockingDeque<Order> dq = bidBook.get(ord.getPriceLimit());
                if (dq != null) {
                    dq.removeIf(o -> o.getOrderId() == orderId);
                    if (dq.isEmpty()) bidBook.remove(ord.getPriceLimit());
                }
            }
        }
        return true;
    }

    // ---------------- Price History ----------------
    public String getPriceLimitHistory(String month) {
        Path historyPath = Paths.get(HISTORY_FILE);
        if (!Files.exists(historyPath)) return "{ \"history\": [] }";
        try {
            String historyJson = Files.readString(historyPath);
            List<Trade> history = JsonUtils.parseTrades(historyJson);
            if (history == null) return "{ \"history\": [] }";

            Map<String, List<Trade>> byDay = new TreeMap<>();
            for (Trade t : history) {
                Calendar cal = Calendar.getInstance();
                cal.setTimeInMillis(t.getTimestamp());
                String keyMonth = String.format("%02d", cal.get(Calendar.MONTH) + 1);
                if (!keyMonth.equals(month)) continue;
                String day = String.format("%02d%02d%04d", cal.get(Calendar.DAY_OF_MONTH), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.YEAR));
                byDay.computeIfAbsent(day, k -> new ArrayList<>()).add(t);
            }

            List<Map<String,Object>> summary = new ArrayList<>();
            for (Map.Entry<String, List<Trade>> e : byDay.entrySet()) {
                List<Trade> list = e.getValue();
                if (list.isEmpty()) continue;
                long open = list.get(0).getPrice();
                long close = list.get(list.size() - 1).getPrice();
                long max = open;
                long min = open;
                for (Trade t : list) {
                    long p = t.getPrice();
                    if (p > max) max = p;
                    if (p < min) min = p;
                }
                Map<String,Object> daySummary = new LinkedHashMap<>();
                daySummary.put("day", e.getKey());
                daySummary.put("open", open);
                daySummary.put("close", close);
                daySummary.put("max", max);
                daySummary.put("min", min);
                summary.add(daySummary);
            }
            return JsonUtils.createHistoryJson(summary);
            } catch (Throwable e) {
                return "{ \"history\": [] }";
            }
    }
}
