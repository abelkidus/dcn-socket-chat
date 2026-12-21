# DCN Socket Chat (TCP & UDP)

This project contains separate **TCP** and **UDP** client-server chat applications built with plain Java sockets and a **Java Swing** graphical user interface (no external libraries).

## Project Structure

```text
dcn-socket-chat/
├── src/
│   ├── common/   # Shared Swing frames and callback interfaces
│   ├── tcp/      # TCP chat server and client implementation
│   └── udp/      # UDP chat server and client implementation
├── .gitignore
├── README.md
└── SPEC.md
```

## Compile

From the project root (`dcn-socket-chat/`), compile all packages into `out/`:

```bash
javac -d out src/common/*.java src/tcp/*.java src/udp/*.java
```

Or compile each application separately:

```bash
# TCP only
javac -d out src/common/*.java src/tcp/*.java

# UDP only
javac -d out src/common/*.java src/udp/*.java
```

## Run

### TCP Chat Application (Default Port: 5000)

Start the server:

```bash
java -cp out tcp.TCPServerMain
```

Start each client (in separate terminals):

```bash
java -cp out tcp.TCPClientMain
```

### UDP Chat Application (Default Port: 6000)

Start the server:

```bash
java -cp out udp.UDPServerMain
```

Start each client (in separate terminals):

```bash
java -cp out udp.UDPClientMain
```

## Demonstration Note

For the live demonstration, run **1 server instance** and **at least 3 client instances** (either for the TCP app or the UDP app) to showcase multi-client broadcasting, connection/disconnection handling, and client IP tracking.
