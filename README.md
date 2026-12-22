# DCN Socket Chat (TCP & UDP)

This project contains separate, standalone **TCP** and **UDP** client-server chat applications built with plain Java sockets and a **Java Swing** graphical user interface (4 files total, no external libraries).

## Project Structure

```text
dcn-socket-chat/
├── src/
│   ├── tcp/
│   │   ├── TCPServer.java   # TCP chat server (default port 5000)
│   │   └── TCPClient.java   # TCP chat client
│   └── udp/
│       ├── UDPServer.java   # UDP chat server (default port 6000)
│       └── UDPClient.java   # UDP chat client
├── .gitignore
├── README.md
└── SPEC.md
```

## Compile

From the project root (`dcn-socket-chat/`), compile all 4 Java files into `out/`:

```bash
javac -d out src/tcp/*.java src/udp/*.java
```

Or compile each application separately:

```bash
# TCP only
javac -d out src/tcp/*.java

# UDP only
javac -d out src/udp/*.java
```

## Run

### TCP Chat Application (Default Port: 5000)

Start the server:

```bash
java -cp out tcp.TCPServer
```

Start each client (in separate terminals):

```bash
java -cp out tcp.TCPClient
```

### UDP Chat Application (Default Port: 6000)

Start the server:

```bash
java -cp out udp.UDPServer
```

Start each client (in separate terminals):

```bash
java -cp out udp.UDPClient
```

## Demonstration Note

For the live demonstration, run **1 server instance** and **at least 3 client instances** (either for the TCP app or the UDP app) to showcase multi-client broadcasting, connection/disconnection handling, and client IP tracking.
