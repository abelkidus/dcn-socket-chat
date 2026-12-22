# DCN Socket Chat — Project Specification

## 1. Assignment Goal

Build Java TCP and UDP socket programming client-server chat applications (maximum 5 group members) using a simple, beginner-friendly 4-file design suitable for an introductory Java OOP course.

## 2. Project Structure

The project contains **only 4 Java files total** (each application is standalone):

- **TCP Application (default port `5000`):**
  - `src/tcp/TCPServer.java`
  - `src/tcp/TCPClient.java`
- **UDP Application (default port `6000`):**
  - `src/udp/UDPServer.java`
  - `src/udp/UDPClient.java`

## 3. Coding Style Constraints (Strict)

- **Plain Java only** (JDK standard library only; no external libraries).
- **Basic OOP concepts only:** classes, constructors, fields, methods, `extends JFrame`, `ArrayList` with `synchronized` methods, basic `Thread` / `Runnable`, and `try/catch/finally`.
- **Basic Swing components only:** `JFrame`, `JPanel`, `JLabel`, `JTextField`, `JTextArea`, `JScrollPane`, `JButton`, and `JOptionPane`.
- **Simple layouts only:** `BorderLayout`, `FlowLayout`, and `GridLayout`.
- Use standard **named classes or anonymous inner classes** for `ActionListener`, `WindowAdapter`, and `Runnable`.
- **Do NOT use:**
  - Lambda expressions (`->`)
  - Method references (`::`)
  - Java Streams
  - `var`
  - `CopyOnWriteArrayList`
  - `ConcurrentHashMap`
  - `ExecutorService`
- Use `SwingUtilities.invokeLater(new Runnable() { ... })` for all UI updates triggered from background threads.

## 4. Assignment & Functional Requirements

1. Build **two separate applications**: a TCP-based chat and a UDP-based chat.
2. The **server** listens for incoming client connections/registrations and displays connected clients along with their IP addresses (plus a server event log).
3. **Clients** connect to the server (host, port, username) and send messages to other connected clients.
4. Any message sent by a client appears on **ALL connected clients** (including the sender).
5. Clients can **connect or disconnect at any time** (including closing the window via the **X** button) without crashing or affecting the server or other clients.
6. A client can **only send messages when at least one other client is connected** (total connected clients ≥ 2). Disable the Send button and guard sending logic when the client is alone.

## 5. Networking & Protocol Design

### TCP Application (Default Port: `5000`)

- Uses `ServerSocket` on the server and `Socket` on each client.
- Spawns one `Thread` per connected client (`Runnable`).
- Stores connected clients in an `ArrayList` managed with `synchronized` methods.
- Performs clean cleanup on client disconnect or `IOException` (closing streams/sockets, removing the client, updating the displayed client list, and broadcasting the new count/status).
- **Simple TCP text protocol:**
  - The client sends its username as its **first line**.
  - The server sends `COUNT:<n>` whenever the connected client count changes.
  - The server sends normal chat/system lines for everything else.

### UDP Application (Default Port: `6000`)

- Uses `DatagramSocket` and `DatagramPacket`.
- Each client uses an ephemeral port (`new DatagramSocket()`).
- Server stores registered clients in an `ArrayList` managed with `synchronized` methods.
- **Simple UDP text protocol:**
  - `JOIN:<name>` — registers a client with the server.
  - `LEAVE:<name>` — unregisters a client from the server.
  - `MSG:<name>:<text>` — sends a chat message (parse with split limit `3` so colons in `<text>` do not break parsing).
  - `COUNT:<n>` — notifies clients of the current number of connected clients.
- Clients send `LEAVE:<name>` both on the **Disconnect** button and when closing the window.

## 6. Demonstration Requirements

1. **Live demo** running 1 server instance and **at least 3 client instances**.
2. **Code walkthrough** covering both the TCP and UDP applications.
3. **Protocol comparison** covering:
   - Connection
   - Reliability
   - Data transmission
   - Error handling
