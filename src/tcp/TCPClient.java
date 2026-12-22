package tcp;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

public class TCPClient extends JFrame {

    private JTextField hostField;
    private JTextField portField;
    private JTextField usernameField;
    private JButton connectButton;
    private JButton disconnectButton;
    private JLabel statusLabel;

    private JTextArea chatArea;
    private JTextField messageField;
    private JButton sendButton;

    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;

    private boolean connected = false;
    private int connectedCount = 0;

    public TCPClient() {
        super("TCP Chat Client");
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
        portField = new JTextField("5000", 5);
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
                disconnectFromServer(false);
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
                disconnectFromServer(true);
            }
        });
    }

    private void connectToServer() {
        String host = hostField.getText().trim();
        String portText = portField.getText().trim();
        String username = usernameField.getText().trim();

        if (username.length() == 0) {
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

        Socket newSocket = null;
        try {
            // Open a TCP connection to the server
            newSocket = new Socket(host, port);
            BufferedReader newIn = new BufferedReader(new InputStreamReader(newSocket.getInputStream()));
            PrintWriter newOut = new PrintWriter(newSocket.getOutputStream(), true);

            // Send the username as the first line (matches TCPServer protocol)
            newOut.println(username);

            setConnectionState(newSocket, newIn, newOut, true, 0);

            hostField.setEnabled(false);
            portField.setEnabled(false);
            usernameField.setEnabled(false);
            connectButton.setEnabled(false);
            disconnectButton.setEnabled(true);
            messageField.setEnabled(false);
            sendButton.setEnabled(false);
            statusLabel.setText("Connected - Waiting for another client...");

            appendChat("[System] Connected to " + host + ":" + port + " as " + username + ".");
            startListenerThread(newSocket, newIn);
        } catch (IOException e) {
            if (newSocket != null && !newSocket.isClosed()) {
                try {
                    newSocket.close();
                } catch (IOException closeEx) {
                    // Ignore close errors after failed connect
                }
            }
            JOptionPane.showMessageDialog(
                this,
                "Could not connect to server: " + e.getMessage(),
                "Connection Failed",
                JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void startListenerThread(final Socket currentSocket, final BufferedReader currentIn) {
        // Read server messages on a background thread so the GUI stays responsive
        Thread listenerThread = new Thread(new Runnable() {
            public void run() {
                boolean droppedUnexpectedly = false;
                try {
                    String line;
                    while ((line = currentIn.readLine()) != null) {
                        if (line.startsWith("COUNT:")) {
                            handleCountUpdate(line);
                        } else {
                            appendChat(line);
                        }
                    }
                    // readLine() returned null: server closed the connection
                    if (isCurrentConnection(currentSocket)) {
                        droppedUnexpectedly = true;
                    }
                } catch (IOException e) {
                    if (isCurrentConnection(currentSocket)) {
                        droppedUnexpectedly = true;
                    }
                } finally {
                    if (droppedUnexpectedly && isCurrentConnection(currentSocket)) {
                        closeCurrentConnection();
                        appendChat("[System] Disconnected from server.");
                        resetUIToDisconnected();
                    }
                    // Safe to close currentIn here because readLine() has already exited on this thread.
                    if (currentIn != null) {
                        try {
                            currentIn.close();
                        } catch (IOException e) {
                            // Ignore close errors
                        }
                    }
                }
            }
        });
        listenerThread.start();
    }

    private void handleCountUpdate(String line) {
        String countText = line.substring(6).trim();
        final int count;
        try {
            count = Integer.parseInt(countText);
        } catch (NumberFormatException e) {
            return;
        }

        setConnectedCount(count);

        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                if (!isConnected()) {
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

        synchronized (this) {
            if (!connected || connectedCount < 2 || out == null) {
                return;
            }
            out.println(text);
        }

        messageField.setText("");
        messageField.requestFocus();
    }

    private void disconnectFromServer(boolean windowClosing) {
        boolean wasConnected = closeCurrentConnection();
        if (!windowClosing) {
            if (wasConnected) {
                appendChat("[System] Disconnected from server.");
            }
            resetUIToDisconnected();
        }
    }

    private synchronized void setConnectionState(Socket newSocket, BufferedReader newIn, PrintWriter newOut, boolean isConnected, int count) {
        socket = newSocket;
        in = newIn;
        out = newOut;
        connected = isConnected;
        connectedCount = count;
    }

    private synchronized boolean isConnected() {
        return connected;
    }

    private synchronized boolean isCurrentConnection(Socket checkSocket) {
        return connected && socket == checkSocket;
    }

    private synchronized void setConnectedCount(int count) {
        connectedCount = count;
    }

    private boolean closeCurrentConnection() {
        Socket oldSocket;
        PrintWriter oldOut;
        boolean wasConnected;

        synchronized (this) {
            wasConnected = connected;
            connected = false;
            connectedCount = 0;
            oldSocket = socket;
            oldOut = out;
            socket = null;
            out = null;
            in = null;
        }

        // Close the socket FIRST so a blocked in.readLine() immediately throws IOException
        // and exits the listener thread. Calling in.close() before socket.close() can hang
        // because BufferedReader.readLine() and close() share the same internal lock.
        if (oldSocket != null && !oldSocket.isClosed()) {
            try {
                oldSocket.close();
            } catch (IOException e) {
                // Ignore close errors
            }
        }
        if (oldOut != null) {
            oldOut.close();
        }
        // Note: BufferedReader 'in' is closed by the listener thread's finally block
        // once readLine() has unblocked and exited.

        return wasConnected;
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
                TCPClient client = new TCPClient();
                client.setVisible(true);
            }
        });
    }
}
