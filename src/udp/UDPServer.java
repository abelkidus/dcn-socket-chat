package udp;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

public class UDPServer extends JFrame {

    private static final int PORT = 6000;
    private static final int BUFFER_SIZE = 1024;

    private JLabel statusLabel;
    private JTextArea clientsArea;
    private JTextArea logArea;

    // DatagramSocket sends and receives UDP packets without creating a persistent connection.
    private DatagramSocket serverSocket;
    private volatile boolean running = true;
    private ArrayList<ClientInfo> clients = new ArrayList<ClientInfo>();

    public UDPServer() {
        super("UDP Chat Server (Port " + PORT + ")");
        buildGUI();
        setupWindowCloseHandler();
        startServer();
    }

    private void buildGUI() {
        setSize(700, 450);
        setLayout(new BorderLayout());
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        // Top panel: shows server status and connected client count
        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        statusLabel = new JLabel("UDP Server starting on port " + PORT + " | Connected: 0");
        topPanel.add(statusLabel);
        add(topPanel, BorderLayout.NORTH);

        // Left (West) panel: lists registered clients and their IP addresses
        JPanel clientsPanel = new JPanel(new BorderLayout());
        JLabel clientsLabel = new JLabel("Connected Clients (IP)");
        clientsArea = new JTextArea(18, 22);
        clientsArea.setEditable(false);
        JScrollPane clientsScroll = new JScrollPane(clientsArea);
        clientsPanel.add(clientsLabel, BorderLayout.NORTH);
        clientsPanel.add(clientsScroll, BorderLayout.CENTER);
        add(clientsPanel, BorderLayout.WEST);

        // Center panel: shows server log events (joins, messages, leaves, errors)
        JPanel logPanel = new JPanel(new BorderLayout());
        JLabel logLabel = new JLabel("Server Log");
        logArea = new JTextArea(18, 40);
        logArea.setEditable(false);
        JScrollPane logScroll = new JScrollPane(logArea);
        logPanel.add(logLabel, BorderLayout.NORTH);
        logPanel.add(logScroll, BorderLayout.CENTER);
        add(logPanel, BorderLayout.CENTER);

        setLocationRelativeTo(null);
    }

    private void setupWindowCloseHandler() {
        addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) {
                stopServer();
            }
        });
    }

    private void startServer() {
        // Run the receive loop on a background thread so the Swing GUI does not freeze.
        Thread serverThread = new Thread(new Runnable() {
            public void run() {
                boolean started = false;
                try {
                    // DatagramSocket binds to port 6000 to receive connectionless UDP packets.
                    // Unlike TCP's ServerSocket, there is no accept() step or per-client Socket.
                    serverSocket = new DatagramSocket(PORT);
                    started = true;
                    updateStatus("UDP Server running on port " + PORT + " | Connected: 0");
                    appendLog("UDP Server started on port " + PORT + ". Waiting for packets...");

                    while (running) {
                        // DatagramPacket holds the byte buffer for one incoming UDP packet
                        // plus the sender's IP address and port after receive() finishes.
                        byte[] buffer = new byte[BUFFER_SIZE];
                        DatagramPacket packet = new DatagramPacket(buffer, buffer.length);

                        // receive() blocks until a UDP datagram arrives on port 6000.
                        serverSocket.receive(packet);

                        try {
                            String message = new String(
                                packet.getData(),
                                0,
                                packet.getLength(),
                                StandardCharsets.UTF_8
                            ).trim();

                            InetAddress senderAddress = packet.getAddress();
                            int senderPort = packet.getPort();
                            handlePacket(message, senderAddress, senderPort);
                        } catch (Exception packetError) {
                            // One malformed packet must never stop the server loop.
                            appendLog("Error handling packet: " + packetError.getMessage());
                        }
                    }
                } catch (IOException e) {
                    if (!started || running) {
                        appendLog("UDP Server error: " + e.getMessage());
                        updateStatus("UDP Server error on port " + PORT);
                    }
                } finally {
                    stopServer();
                }
            }
        });
        serverThread.start();
    }

    private void handlePacket(String message, InetAddress senderAddress, int senderPort) {
        String senderIP = senderAddress.getHostAddress();

        if (message.startsWith("JOIN:")) {
            // JOIN:<name> registers this client's IP and port with the server.
            String username = message.substring(5).trim();
            if (username.length() == 0) {
                username = "Anonymous";
            }
            handleJoin(senderAddress, senderPort, username);
        } else if (message.startsWith("LEAVE:")) {
            // LEAVE:<name> unregisters this client and triggers a fresh COUNT:<n> broadcast.
            handleLeave(senderAddress, senderPort);
        } else if (message.startsWith("MSG:")) {
            // MSG:<name>:<text> — split with limit 3 so colons inside the chat text do not break parsing.
            String[] parts = message.split(":", 3);
            if (parts.length < 3) {
                appendLog("Ignored malformed MSG from " + senderIP + " (" + senderPort + ")");
                return;
            }
            String text = parts[2].trim();
            if (text.length() == 0) {
                return;
            }
            handleChatMessage(senderAddress, senderPort, text);
        } else {
            appendLog("Ignored unknown packet from " + senderIP + " (" + senderPort + "): " + message);
        }
    }

    private synchronized ClientInfo findClient(InetAddress address, int port) {
        for (int i = 0; i < clients.size(); i++) {
            ClientInfo c = clients.get(i);
            if (c.matches(address, port)) {
                return c;
            }
        }
        return null;
    }

    private synchronized void addOrUpdateClient(InetAddress address, int port, String username) {
        ClientInfo existing = findClient(address, port);
        if (existing != null) {
            existing.setUsername(username);
        } else {
            clients.add(new ClientInfo(address, port, username));
        }
    }

    private synchronized ClientInfo removeClient(InetAddress address, int port) {
        for (int i = 0; i < clients.size(); i++) {
            ClientInfo c = clients.get(i);
            if (c.matches(address, port)) {
                clients.remove(i);
                return c;
            }
        }
        return null;
    }

    private synchronized void handleJoin(InetAddress address, int port, String username) {
        addOrUpdateClient(address, port, username);
        updateClientsDisplay();
        String ip = address.getHostAddress();
        appendLog(username + " - " + ip + " (" + port + ") joined the chat. (Connected: " + clients.size() + ")");
        broadcast("[Server] " + username + " joined the chat.");
        // COUNT:<n> tells all clients how many users are currently connected (unlocks Send at >= 2).
        broadcast("COUNT:" + clients.size());
    }

    private synchronized void handleLeave(InetAddress address, int port) {
        ClientInfo removed = removeClient(address, port);
        if (removed == null) {
            return;
        }
        String username = removed.getUsername();
        String ip = removed.getAddress().getHostAddress();
        updateClientsDisplay();
        appendLog(username + " - " + ip + " (" + port + ") left the chat. (Connected: " + clients.size() + ")");
        broadcast("[Server] " + username + " left the chat.");
        broadcast("COUNT:" + clients.size());
    }

    private synchronized void handleChatMessage(InetAddress address, int port, String text) {
        ClientInfo sender = findClient(address, port);
        // Only broadcast if the sender is registered and at least 2 clients are connected.
        if (sender == null || clients.size() < 2) {
            return;
        }
        String formatted = sender.getUsername() + ": " + text;
        appendLog(formatted);
        broadcast(formatted);
    }

    private synchronized void sendPacket(String text, InetAddress address, int port) {
        if (serverSocket == null || serverSocket.isClosed()) {
            return;
        }
        try {
            byte[] data = text.getBytes(StandardCharsets.UTF_8);
            DatagramPacket packet = new DatagramPacket(data, data.length, address, port);
            serverSocket.send(packet);
        } catch (IOException e) {
            appendLog("Failed to send packet to " + address.getHostAddress() + " (" + port + "): " + e.getMessage());
        }
    }

    private synchronized void broadcast(String text) {
        for (int i = 0; i < clients.size(); i++) {
            ClientInfo c = clients.get(i);
            sendPacket(text, c.getAddress(), c.getPort());
        }
    }

    private synchronized void stopServer() {
        running = false;
        if (serverSocket != null && !serverSocket.isClosed()) {
            serverSocket.close();
        }
    }

    private synchronized void updateClientsDisplay() {
        final StringBuilder listText = new StringBuilder();
        for (int i = 0; i < clients.size(); i++) {
            ClientInfo c = clients.get(i);
            listText.append(c.getUsername())
                .append(" - ")
                .append(c.getAddress().getHostAddress())
                .append(" (")
                .append(c.getPort())
                .append(")\n");
        }
        final int count = clients.size();

        // All Swing UI updates from background threads must run on the EDT.
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                clientsArea.setText(listText.toString());
                statusLabel.setText("UDP Server running on port " + PORT + " | Connected: " + count);
            }
        });
    }

    private void updateStatus(final String text) {
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                statusLabel.setText(text);
            }
        });
    }

    private void appendLog(final String message) {
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                logArea.append(message + "\n");
                logArea.setCaretPosition(logArea.getDocument().getLength());
            }
        });
    }

    // Stores one registered UDP client. Matching by both IP and port lets
    // multiple clients run on 127.0.0.1 at the same time without colliding.
    private class ClientInfo {
        private InetAddress address;
        private int port;
        private String username;

        public ClientInfo(InetAddress address, int port, String username) {
            this.address = address;
            this.port = port;
            this.username = username;
        }

        public InetAddress getAddress() {
            return address;
        }

        public int getPort() {
            return port;
        }

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public boolean matches(InetAddress otherAddress, int otherPort) {
            return this.address != null && this.address.equals(otherAddress) && this.port == otherPort;
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                UDPServer server = new UDPServer();
                server.setVisible(true);
            }
        });
    }
}
