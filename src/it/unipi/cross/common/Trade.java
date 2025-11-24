package it.unipi.cross.common;


// Class representing a compleated trade (user for notifications and history)

public class Trade {
    private final String buyer;
    private final String seller;
    private final long price;
    private final long size;
    private final long timestamp;

    public Trade(String buyer, String seller, long price, long size, long timestamp) {
        this.buyer = buyer;
        this.seller = seller;
        this.price = price;
        this.size = size;
        this.timestamp = timestamp;
    }

    // getters
    public String getBuyer() { return buyer; }
    public String getSeller() { return seller; }
    public long getPrice() { return price; }
    public long getSize() { return size; }
    public long getTimestamp() { return timestamp; }

    @Override
    public String toString() {
        return "Trade{" +
                "buyer='" + buyer + '\'' +
                ", seller='" + seller + '\'' +
                ", price=" + price +
                ", size=" + size +
                ", timestamp=" + timestamp +
                '}';
    }

}




