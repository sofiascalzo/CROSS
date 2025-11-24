package it.unipi.cross.common;

import java.util.concurrent.atomic.AtomicLong;


// Represent Order (Limit, Market, Stop)
public class Order implements Comparable <Order>{

    // static counter for generating unique Order IDs
    private static final AtomicLong ID_COUNTER = new AtomicLong(0);

    private final long orderId;
    private final String username;   
    private final String type;      // ask- bid
    private long size;              // quantity of cryptocurrency
    private final long priceLimit;  // Limit or Stop price (in thousandths of BTC)
    private final long timestamp;   // priority matching


    public Order(String username, String type, long size, long priceLimit) {
        this.orderId = ID_COUNTER.incrementAndGet();
        this.username = username;
        this.type = type;
        this.size = size;
        this.priceLimit = priceLimit;
        this.timestamp = System.currentTimeMillis();
    }

    // getters
    public long getOrderId() {
        return orderId;
    }
    public String getUsername() {
        return username;
    }
    public String getType() {
        return type;
    }
    public long getSize() {
        return size;
    }
    public long getPriceLimit() {
        return priceLimit;
    }
    public long getTimestamp() {
        return timestamp;
    }


    // mutators
    public synchronized void decreaseSize(long amount){
        if(amount <= size){
            size -= amount;
        }
    }

    // compare orders based on price and time priority: trading algorithm
    @Override
    public int compareTo(Order other) {
        // priice priority ( Higher bid price first, Lower ask price first )
        // Logic implemented in OrderBook (with a separate Bid/Ask structures )
        // Time Priority ( older orders first )
        return Long.compare(this.timestamp, other.timestamp);
    }

    @Override
    public String toString() {
        return "Order{" +
                "orderId=" + orderId +
                ", username='" + username + '\'' +
                ", type='" + type + '\'' +
                ", size=" + size +
                ", priceLimit=" + priceLimit +
                ", timestamp=" + timestamp +
                '}';
    }
}

