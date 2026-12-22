package tcp;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

public class TCPServer extends JFrame {

    private static final int PORT = 5000;

    private JLabel statusLabel;
    private JTextArea clientsArea;
    private JTextArea logArea;

    private ServerSocket serverSocket;
    private boolean running = false;
    private ArrayList<ClientHandler> clients = new ArrayList<ClientHandler>();

    public TCPServer() {
        super("TCP Chat Server (Port " + PORT + ")");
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
        statusLabel = new JLabel("Server starting on port " + PORT + " | Connected: 0");
        topPanel.add(statusLabel);
        add(topPanel, BorderLayout.NORTH);

        // Left (West) panel: lists connected clients and their IP addresses
        JPanel clientsPanel = new JPanel(new BorderLayout());
        JLabel clientsLabel = new JLabel("Connected Clients (IP)");
        clientsArea = new JTextArea(18, 20);
        clientsArea.setEditable(false);
        JScrollPane clientsScroll = new JScrollPane(clientsArea);
        clientsPanel.add(clientsLabel, BorderLayout.NORTH);
        clientsPanel.add(clientsScroll, BorderLayout.CENTER);
        add(clientsPanel, BorderLayout.WEST);

        // Center panel: shows server log events (connections, messages, errors)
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
        // Run the server loop on a background thread so the Swing GUI does not freeze.
        Thread serverThread = new Thread(new Runnable() {
            public void run() {
                boolean started = false;
                try {
                    // ServerSocket listens on the given port for incoming TCP client connections.
                    serverSocket = new ServerSocket(PORT);
                    started = true;
                    setRunning(true);
                    updateStatus("Server running on port " + PORT + " | Connected: 0");
                    appendLog("TCP Server started on port " + PORT + ". Waiting for clients...");

                    while (isRunning()) {
                        // accept() blocks (pauses this thread) until a client connects,
                        // then returns a Socket dedicated to communicating with that client.
                        Socket clientSocket = serverSocket.accept();
                        String ipAddress = clientSocket.getInetAddress().getHostAddress();

                        ClientHandler handler = new ClientHandler(clientSocket, ipAddress, "Client-" + getNextClientNumber());
                        addClient(handler);
                        appendLog("New client connected from IP: " + ipAddress + " (stored as " + handler.getUsername() + ")");
                    }
                } catch (IOException e) {
                    if (!started || isRunning()) {
                        appendLog("Server error: " + e.getMessage());
                        updateStatus("Server error on port " + PORT);
                    }
                } finally {
                    stopServer();
                }
            }
        });
        serverThread.start();
    }

    private synchronized boolean isRunning() {
        return running;
    }

    private synchronized void setRunning(boolean value) {
        running = value;
    }

    private synchronized void stopServer() {
        running = false;
        if (serverSocket != null && !serverSocket.isClosed()) {
            try {
                serverSocket.close();
            } catch (IOException e) {
                appendLog("Error closing server socket: " + e.getMessage());
            }
        }
        for (int i = 0; i < clients.size(); i++) {
            clients.get(i).closeSocket();
        }
    }

    private synchronized int getNextClientNumber() {
        return clients.size() + 1;
    }

    private synchronized void addClient(ClientHandler handler) {
        clients.add(handler);
        refreshClientsView();
    }

    private synchronized void refreshClientsView() {
        final StringBuilder listText = new StringBuilder();
        for (int i = 0; i < clients.size(); i++) {
            ClientHandler c = clients.get(i);
            listText.append(c.getUsername()).append(" (").append(c.getIpAddress()).append(")\n");
        }
        final int count = clients.size();

        // All Swing UI updates from background threads must run on the EDT.
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                clientsArea.setText(listText.toString());
                statusLabel.setText("Server running on port " + PORT + " | Connected: " + count);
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

    // Placeholder inner class representing one connected TCP client.
    // Message reading/broadcasting logic will be added in the next step.
    private class ClientHandler {
        private Socket socket;
        private String ipAddress;
        private String username;

        public ClientHandler(Socket socket, String ipAddress, String username) {
            this.socket = socket;
            this.ipAddress = ipAddress;
            this.username = username;
        }

        public Socket getSocket() {
            return socket;
        }

        public String getIpAddress() {
            return ipAddress;
        }

        public String getUsername() {
            return username;
        }

        public void closeSocket() {
            if (socket != null && !socket.isClosed()) {
                try {
                    socket.close();
                } catch (IOException e) {
                    // Ignore close errors during shutdown
                }
            }
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                TCPServer server = new TCPServer();
                server.setVisible(true);
            }
        });
    }
}
