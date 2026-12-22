package udp;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

public class UDPClient extends JFrame {

    private static final int BUFFER_SIZE = 1024;

    private JTextField hostField;
    private JTextField portField;
    private JTextField usernameField;
    private JButton connectButton;
    private JButton disconnectButton;
    private JLabel statusLabel;

    private JTextArea chatArea;
    private JTextField messageField;
    private JButton sendButton;

    private DatagramSocket socket;
    private InetAddress serverAddress;
    private int serverPort;
    private String username = "";

    private boolean connected = false;
    private int connectedCount = 0;

    public UDPClient() {
        super("UDP Chat Client");
        buildGUI();
        setupListeners();
    }

    private void buildGUI() {
        setSize(720, 450);
        setLayout(new BorderLayout());
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        // Top panel: connection fields, buttons, and status label
        JPanel topPanel = new JPanel(new GridLayout(2, 1));

        JPanel connectionRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        connectionRow.add(new JLabel("Server IP:"));
        hostField = new JTextField("127.0.0.1", 10);
        connectionRow.add(hostField);

        connectionRow.add(new JLabel("Port:"));
        portField = new JTextField("6000", 5);
        connectionRow.add(portField);

        connectionRow.add(new JLabel("Username:"));
        usernameField = new JTextField("", 10);
        connectionRow.add(usernameField);

        connectButton = new JButton("Connect");
        disconnectButton = new JButton("Disconnect");
        disconnectButton.setEnabled(false);
        connectionRow.add(connectButton);
        connectionRow.add(disconnectButton);

        JPanel statusRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        statusLabel = new JLabel("Status: Disconnected");
        statusRow.add(statusLabel);

        topPanel.add(connectionRow);
        topPanel.add(statusRow);
        add(topPanel, BorderLayout.NORTH);

        // Center panel: scrollable chat history
        chatArea = new JTextArea();
        chatArea.setEditable(false);
        chatArea.setLineWrap(true);
        chatArea.setWrapStyleWord(true);
        JScrollPane chatScroll = new JScrollPane(chatArea);
        add(chatScroll, BorderLayout.CENTER);

        // Bottom panel: message input field and Send button
        JPanel bottomPanel = new JPanel(new BorderLayout());
        messageField = new JTextField();
        messageField.setEnabled(false);
        sendButton = new JButton("Send");
        sendButton.setEnabled(false);
        bottomPanel.add(messageField, BorderLayout.CENTER);
        bottomPanel.add(sendButton, BorderLayout.EAST);
        add(bottomPanel, BorderLayout.SOUTH);

        setLocationRelativeTo(null);
    }

    private void setupListeners() {
        connectButton.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                connectToServer();
            }
        });

        disconnectButton.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                disconnect();
            }
        });

        ActionListener sendAction = new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                sendMessage();
            }
        };

        sendButton.addActionListener(sendAction);
        messageField.addActionListener(sendAction);

        addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) {
                disconnect(true);
            }
        });
    }

    private void connectToServer() {
        String host = hostField.getText().trim();
        String portText = portField.getText().trim();
        String enteredUsername = usernameField.getText().trim();

        if (enteredUsername.length() == 0) {
            JOptionPane.showMessageDialog(this, "Please enter a username.", "Missing Username", JOptionPane.WARNING_MESSAGE);
            usernameField.requestFocus();
            return;
        }

        if (host.length() == 0) {
            JOptionPane.showMessageDialog(this, "Please enter the server IP address.", "Missing Server IP", JOptionPane.WARNING_MESSAGE);
            hostField.requestFocus();
            return;
        }

        int port;
        try {
            port = Integer.parseInt(portText);
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Port must be a valid number.", "Invalid Port", JOptionPane.WARNING_MESSAGE);
            portField.requestFocus();
            return;
        }

        if (port < 1 || port > 65535) {
            JOptionPane.showMessageDialog(this, "Port must be between 1 and 65535.", "Invalid Port", JOptionPane.WARNING_MESSAGE);
            portField.requestFocus();
            return;
        }

        DatagramSocket newSocket = null;
        try {
            InetAddress targetAddress = InetAddress.getByName(host);

            // Passing no port lets the OS assign a unique free (ephemeral) port to this client.
            // That way, multiple UDPClient windows can run on the same computer (127.0.0.1)
            // without a "port already in use" conflict.
            newSocket = new DatagramSocket();

            setConnectionState(newSocket, targetAddress, port, enteredUsername, true, 0);
            sendPacketTo(newSocket, targetAddress, port, "JOIN:" + enteredUsername);

            hostField.setEnabled(false);
            portField.setEnabled(false);
            usernameField.setEnabled(false);
            connectButton.setEnabled(false);
            disconnectButton.setEnabled(true);
            messageField.setEnabled(false);
            sendButton.setEnabled(false);
            statusLabel.setText("Connected - Waiting for another client...");

            appendChat("[System] Joined UDP server at " + host + ":" + port + " as " + enteredUsername + ".");
            startListenerThread(newSocket);
        } catch (UnknownHostException e) {
            setConnectionState(null, null, 0, "", false, 0);
            if (newSocket != null && !newSocket.isClosed()) {
                newSocket.close();
            }
            JOptionPane.showMessageDialog(
                this,
                "Could not find host: " + host,
                "Unknown Host",
                JOptionPane.ERROR_MESSAGE
            );
        } catch (IOException e) {
            setConnectionState(null, null, 0, "", false, 0);
            if (newSocket != null && !newSocket.isClosed()) {
                newSocket.close();
            }
            JOptionPane.showMessageDialog(
                this,
                "Could not connect to UDP server: " + e.getMessage(),
                "Connection Failed",
                JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void startListenerThread(final DatagramSocket currentSocket) {
        // Read incoming UDP packets on a background thread so the GUI stays responsive.
        Thread listenerThread = new Thread(new Runnable() {
            public void run() {
                while (isCurrentConnection(currentSocket)) {
                    try {
                        byte[] buffer = new byte[BUFFER_SIZE];
                        DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                        currentSocket.receive(packet);

                        String message = new String(
                            packet.getData(),
                            0,
                            packet.getLength(),
                            StandardCharsets.UTF_8
                        ).trim();

                        if (message.length() == 0) {
                            continue;
                        }

                        if (message.startsWith("COUNT:")) {
                            handleCountUpdate(message, currentSocket);
                        } else {
                            appendChat(message);
                        }
                    } catch (SocketException e) {
                        // Normal when disconnect() closes the socket to unblock receive().
                        if (isCurrentConnection(currentSocket)) {
                            appendChat("[System] Socket closed: " + e.getMessage());
                        }
                        break;
                    } catch (IOException e) {
                        if (isCurrentConnection(currentSocket)) {
                            appendChat("[System] Receive error: " + e.getMessage());
                        }
                        break;
                    }
                }
            }
        });
        listenerThread.start();
    }

    private void handleCountUpdate(String message, final DatagramSocket currentSocket) {
        String countText = message.substring(6).trim();
        final int count;
        try {
            count = Integer.parseInt(countText);
        } catch (NumberFormatException e) {
            return;
        }

        setConnectedCount(count);

        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                if (!isCurrentConnection(currentSocket)) {
                    return;
                }
                if (count >= 2) {
                    messageField.setEnabled(true);
                    sendButton.setEnabled(true);
                    statusLabel.setText("Connected (" + count + " online) - Ready to chat");
                } else {
                    messageField.setEnabled(false);
                    sendButton.setEnabled(false);
                    statusLabel.setText("Connected (" + count + " online) - Waiting for another client...");
                }
            }
        });
    }

    private void sendMessage() {
        String text = messageField.getText().trim();
        if (text.length() == 0) {
            return;
        }

        DatagramSocket activeSocket;
        InetAddress activeAddress;
        int activePort;
        String activeUsername;

        synchronized (this) {
            if (!connected || connectedCount < 2 || socket == null || socket.isClosed()) {
                return;
            }
            activeSocket = socket;
            activeAddress = serverAddress;
            activePort = serverPort;
            activeUsername = username;
        }

        try {
            sendPacketTo(activeSocket, activeAddress, activePort, "MSG:" + activeUsername + ":" + text);
            messageField.setText("");
            messageField.requestFocus();
        } catch (IOException e) {
            appendChat("[System] Could not send message: " + e.getMessage());
        }
    }

    private void disconnect() {
        disconnect(false);
    }

    private void disconnect(boolean windowClosing) {
        DatagramSocket oldSocket;
        InetAddress oldAddress;
        int oldPort;
        String oldUsername;

        synchronized (this) {
            // Guard against double-disconnect or closing while already disconnected.
            if (!connected) {
                return;
            }
            connected = false;
            connectedCount = 0;
            oldSocket = socket;
            oldAddress = serverAddress;
            oldPort = serverPort;
            oldUsername = username;
            socket = null;
            serverAddress = null;
            serverPort = 0;
            username = "";
        }

        // FIRST send LEAVE while the socket is still open so the server removes this client.
        if (oldSocket != null && !oldSocket.isClosed() && oldAddress != null) {
            try {
                sendPacketTo(oldSocket, oldAddress, oldPort, "LEAVE:" + oldUsername);
            } catch (IOException e) {
                // Ignore send errors while disconnecting
            }
        }

        // THEN immediately close the socket so a blocked receive() throws SocketException
        // and the listener thread exits right away without hanging.
        if (oldSocket != null && !oldSocket.isClosed()) {
            oldSocket.close();
        }

        if (!windowClosing) {
            appendChat("[System] Disconnected from server.");
            resetUIToDisconnected();
        }
    }

    private void sendPacketTo(DatagramSocket targetSocket, InetAddress targetAddress, int targetPort, String text) throws IOException {
        if (targetSocket == null || targetSocket.isClosed() || targetAddress == null) {
            return;
        }
        byte[] data = text.getBytes(StandardCharsets.UTF_8);
        DatagramPacket packet = new DatagramPacket(data, data.length, targetAddress, targetPort);
        targetSocket.send(packet);
    }

    private synchronized void setConnectionState(
        DatagramSocket newSocket,
        InetAddress newAddress,
        int newPort,
        String newUsername,
        boolean isConnected,
        int count
    ) {
        socket = newSocket;
        serverAddress = newAddress;
        serverPort = newPort;
        username = newUsername;
        connected = isConnected;
        connectedCount = count;
    }

    private synchronized boolean isCurrentConnection(DatagramSocket checkSocket) {
        return connected && socket == checkSocket;
    }

    private synchronized void setConnectedCount(int count) {
        connectedCount = count;
    }

    private void resetUIToDisconnected() {
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                hostField.setEnabled(true);
                portField.setEnabled(true);
                usernameField.setEnabled(true);
                connectButton.setEnabled(true);
                disconnectButton.setEnabled(false);
                messageField.setEnabled(false);
                sendButton.setEnabled(false);
                messageField.setText("");
                statusLabel.setText("Status: Disconnected");
            }
        });
    }

    private void appendChat(final String message) {
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                chatArea.append(message + "\n");
                chatArea.setCaretPosition(chatArea.getDocument().getLength());
            }
        });
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                UDPClient client = new UDPClient();
                client.setVisible(true);
            }
        });
    }
}
