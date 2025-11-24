package it.unipi.cross.server;

import it.unipi.cross.common.Order;

// Runnable che esegue un ordine tramite OrderBookManager
public class TradeProcessor implements Runnable {

    private final OrderBookManager manager;
    private final Order order;

    public TradeProcessor(OrderBookManager manager, Order order) {
        this.manager = manager;
        this.order = order;
    }

    @Override
    public void run() {
        manager.processOrder(order);
    }
}
