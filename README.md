**CROSS — exChange oRder bOokS Service**

**Summary**
**CROSS** is a lightweight centralized orderbook service implemented in Java, focused on demonstrating order-book mechanics (limit, market, stop orders), matching behavior (price/time priority), persistent TCP sessions for client requests, and UDP-based asynchronous notifications to clients when trades are executed.

**Quick Setup and Run**
Prerequisites:
- Java 11+ (JDK installed)
- Gson library present in `lib/` (project already expects necessary jars in `lib/`)

1) Compile all Java sources:

```bash
cd "$(pwd)"
javac -cp "lib/*" -d bin src/it/unipi/cross/{common,server,client}/*.java
```

2) Start the server (terminal A):

```bash
java -cp "bin:lib/*" it.unipi.cross.server.ServerMain
```

3) Start client 1 (terminal B) — listens locally for UDP notifications on port 50001:

```bash
java -cp "bin:lib/*" it.unipi.cross.client.ClientMain 50001
```

4) Start client 2 (terminal C) — listens on UDP port 50002:

```bash
java -cp "bin:lib/*" it.unipi.cross.client.ClientMain 50002
```

**Notification test (recommended)**

Run this focused test to verify end-to-end matching and UDP notifications. For protocol details and debugging steps, see `udp_notification_flow.md`.

- Terminal B (Client 1 — UDP 50001):
```
register alice pass123
login alice pass123    # client will include its UDP port automatically
insertLimitOrder bid 1000 55000000
```

- Terminal C (Client 2 — UDP 50002):
```
register bob pwd1
login bob pwd1        # client will include its UDP port automatically
insertLimitOrder ask 1000 55000000
```

When the second client inserts the matching ASK at the same price, both clients should receive a UDP notification describing the closed trade(s).

Only these manual steps are required to validate notification delivery; other test scripts in the repository are auxiliary and can be ignored for basic verification. See `udp_notification_flow.md` for low-level payloads and debugging guidance.

**What CROSS does**
- Implements a central order-book for a single asset pair (BTC/USD in this project) supporting:
  - Limit Orders (bid/ask at a specified price)
  - Market Orders (execute at best available price)
  - Stop Orders (trigger to become market orders when a stop price is reached)
  - Order cancellation
  - Price history retrieval

**How the system is split (high-level)**
- `server/` — server-side components
  - `ServerMain` : starts TCP listener, thread pools
  - `ClientHandler` : one runnable per TCP connection; parses requests, keeps session (logged user)
  - `OrderBookManager` : core logic for order insertion, matching, trade creation, notifications
  - `NotificationTask` : sends UDP packets (best-effort) to clients

- `client/` — client-side components
  - `ClientMain` : interactive CLI client; maintains persistent TCP connection to server and starts UDP listener thread
  - `NotificationListener` : listens on UDP port for trade notifications and prints them

- `common/` — shared utilities
  - `JsonUtils` : JSON serialization/deserialization (uses Gson)
  - `ConfigReader` : read local `config/*.txt`
  - Model classes: `Order`, `Trade`, `User`

**Networking & concurrency choices (why these choices)**
- TCP (persistent connection):
  - All client -> server requests (register, login, insert/cancel orders, history) go over a persistent TCP connection.
  - Rationale: TCP ensures reliable delivery and ordering of request/response pairs. Keeping the connection open preserves session state on the server (e.g., which username is associated to the socket), avoids repeated authentication for each request, and reduces handshake/latency overhead.

- UDP (asynchronous notifications):
  - The server sends UDP notifications to logged clients when trades occur (best-effort, low-latency).
  - Rationale: notifications are fire-and-forget; using UDP reduces server load and latency for broadcasting notifications to multiple clients. Loss is acceptable for asynchronous notifications because the system persists trades in history (clients can always request history via TCP if they miss notifications).

- Threads and concurrent data structures:
  - The server uses a thread pool to serve incoming TCP client commands concurrently and another pool for sending notifications.
  - Orderbooks use concurrent collections (price-indexed maps, queues/deques at each price level) to preserve price-time priority and allow concurrent access.

**Order book and matching (how it works)**
- Order types and semantics:
  - Limit Order: add a buy (bid) or sell (ask) at a specific price and volume.
  - Market Order: executed immediately against best available opposite-side orders until filled or exhausted.
  - Stop Order: stored as a stop; when the market reaches the stop price, it is converted to a market order.

- Matching rules:
  - Price priority: best price first (highest bid / lowest ask).
  - Time priority: within the same price level, FIFO for asks and FIFO for bids (the implementation uses queue/deque structures to retain arrival order).

- Data structures used (implementation detail):
  - Price map keyed by price (for fast access to best prices). Typically `ConcurrentSkipListMap<Long, Queue<Order>>` or similar.
  - Within each price, an order queue (LinkedBlockingQueue for asks, LinkedBlockingDeque or queue for bids) to maintain FIFO.

**Client actions (CLI & JSON formats)**
- From interactive client CLI, commands are converted to JSON and sent to the server.

- Important commands and example JSON:
  - register username password
    - JSON: `{"operation":"register","values":{"username":"alice","password":"pass123"}}`

  - login username password [udpPort]
    - JSON: `{"operation":"login","values":{"username":"alice","password":"pass123","udpPort":50001}}`
    - The client sends its UDP listening port on login so the server can send notifications there.

  - insertLimitOrder <bid|ask> <size> <price>
    - JSON: `{"operation":"insertLimitOrder","values":{"type":"bid","size":1000,"price":55000000}}`
    - Expected server response (on success): `{"orderId": 123}`

  - insertMarketOrder <bid|ask> <size>
    - JSON: `{"operation":"insertMarketOrder","values":{"type":"ask","size":500}}`

  - insertStopOrder <bid|ask> <size> <stopPrice>
    - JSON: `{"operation":"insertStopOrder","values":{"type":"bid","size":100,"stopPrice":52000000}}`

  - cancelOrder <orderId>
    - JSON: `{"operation":"cancelOrder","values":{"orderId": 123}}`

  - getPriceHistory MM (month number)
    - JSON: `{"operation":"getPriceHistory","values":{"MM":11}}`

**Server responses (high level)**
- Standard response wrapper for immediate outcomes uses JSON with response codes, e.g.:
  - `{"response":100, "errorMessage":"Login successful."}`
  - `{"response":101, "errorMessage":"User not logged in."}`

- Order insertion should return an object with the assigned order id (spec):
  - `{"orderId": 42}`

**Notification payloads (UDP)**
- The server sends a JSON notification payload to logged clients when trades are executed. The shape is roughly:

```
{
  "notification":"closedTrades",
  "trades": [
    {"buyOrderId":"1","sellOrderId":"2","price":55000000,"size":500,"timestamp": 169...}
  ]
}
```

Clients print these notifications as soon as they arrive (no guaranteed delivery — best-effort).

**Implementation choices**
- Gson for JSON: lightweight, standard Java JSON library.
- Persistent TCP connections: preserve session and reduce handshake overhead; request/response are line-based JSON messages for simple parsing.
- UDP for notifications: low-latency broadcasting; acceptable to drop packets since persistence exists.
- Concurrent collections + thread pools: handle many clients concurrently while preserving price/time ordering.

**How this project demonstrates domain knowledge**
- Order-book semantics used by centralized crypto exchanges (price/time priority, order types, partial fills).
- Trade persistence and retrieval for audit and client reconciliation.

**How this project demonstrates software engineering skills**
- Practical use of Java sockets (TCP for RPC-like requests, UDP for asynchronous events).
- Threading and concurrency (thread pools, concurrent collections) to safely handle multiple simultaneous operations.
- Clear separation of concerns (client/server/common packages).

**Troubleshooting**
- If the server fails to start with "Address already in use", ensure no other instance is running or change the TCP port in `config/server_config.txt`.
- If clients don't receive notifications, check the client UDP port argument when starting `ClientMain` and ensure firewall rules do not block UDP locally.
- Ensure the `lib/` folder contains the Gson jar and other required jars; include `-cp "lib/*"` when compiling/executing.

