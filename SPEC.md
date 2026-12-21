# DCN Socket Chat — Project Specification

## 1. Assignment Goal

Build Java TCP and UDP socket programming client-server chat applications (maximum 5 group members).

## 2. Technology Constraints

- **Language:** Plain Java (JDK standard library only; no external libraries).
- **GUI:** Java Swing.
- **Package Structure:** Three packages under `src/`:
  - `common` — shared Swing frames and callback interfaces.
  - `tcp` — TCP-based server and client implementation.
  - `udp` — UDP-based server and client implementation.

## 3. Functional Requirements

1. Build **two separate applications**: a TCP-based chat and a UDP-based chat.
2. The **server** listens for incoming client connections/registrations and displays connected clients along with their IP addresses, plus a server event log.
3. **Clients** connect to the server using host, port, and username, and send messages to other connected clients.
4. Any message sent by a client appears on **ALL connected clients** (including the sender).
5. Clients can **connect or disconnect at any time** (including closing the window via the **X** button) without crashing or affecting the server or other clients.
6. A client can **only send messages when at least one other client is connected** (total connected clients ≥ 2). Disable the Send button and guard sending logic when the client is alone.
7. All Swing UI updates must run on the **Event Dispatch Thread (EDT)** via `SwingUtilities.invokeLater()`.

## 4. Networking Design

### TCP Application (Default Port: `5000`)

- Uses `ServerSocket` on the server and `Socket` on each client.
- Spawns **one thread per client** (`ClientHandler`).
- Maintains a thread-safe client registry using `CopyOnWriteArrayList`.
- Performs clean cleanup on client disconnect or `IOException` (closing streams/sockets, removing client from registry, updating client list and broadcasting updated state/count).

### UDP Application (Default Port: `6000`)

- Uses `DatagramSocket` and `DatagramPacket`.
- Each client binds to an **ephemeral port** via `new DatagramSocket()`.
- Server maintains a thread-safe `Set<InetSocketAddress>` to track registered clients.
- Uses a custom text protocol:
  - `JOIN:<username>` — registers a client with the server.
  - `LEAVE:<username>` — unregisters a client from the server.
  - `MSG:<username>:<text>` — sends a chat message (parse with split limit `3` so colons inside `<text>` do not break parsing).
  - `COUNT:<n>` — notifies clients of the current number of connected clients.
- Clients send `LEAVE:<username>` both when clicking the **Disconnect** button and when closing the window.

## 5. Demonstration Requirements

1. **Live demo** running 1 server instance and **at least 3 client instances**.
2. **Code walkthrough** covering both the TCP and UDP applications.
3. **Protocol comparison** covering:
   - Connection
   - Reliability
   - Data transmission
   - Error handling
