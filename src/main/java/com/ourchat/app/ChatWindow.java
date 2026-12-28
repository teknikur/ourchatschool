package com.ourchat.app;

import java.awt.Image;
import java.net.URL;
import javax.swing.ImageIcon;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
/**
 *
 * @author artur.berggard
 */
public class ChatWindow extends JFrame {

    private static final int BUTTON_ICON_SIZE = 16;
    private final ImageIcon connectIcon = loadButtonIcon("/connect.png",BUTTON_ICON_SIZE);
    private static final String ALL_RECIPIENT_ID = "ALL";
    private static final RecipientItem EVERYONE_ITEM = new RecipientItem(ALL_RECIPIENT_ID, "Everyone (ALL)");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private record RecipientItem(String userId, String label) {}

    private final JTextField hostField = new JTextField("localhost", 10);
    private final JTextField portField = new JTextField(String.valueOf(ChatServer.DEFAULT_PORT), 5);
    private final JTextField usernameField = new JTextField(10);
    private final JButton connectButton = new JButton("Connect...", connectIcon);
    private final JComboBox<UserStatus> statusBox = new JComboBox<>(UserStatus.values());

    private final DefaultListModel<RecipientItem> userListModel = new DefaultListModel<>();
    private final JList<RecipientItem> userList = new JList<>(userListModel);
    private final JTextArea chatArea = new JTextArea();

    private final JLabel targetLabel = new JLabel("To: Everyone");
    private final JTextField inputField = new JTextField();
    private final JButton sendButton = new JButton("Send");

    private final Map<String, String> displayNamesById = new HashMap<>();
    private ChatClient client;
    private User currentUser;
    private boolean connecting;
    private boolean updatingStatusUi;

    public ChatWindow() {
        super("OurChat");
        initLayout();
        initListeners();
        setDisconnectedControls();

        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        pack();
        setMinimumSize(new Dimension(640, 420));
        setLocationRelativeTo(null);
    }

    private void initLayout() {
        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        setContentPane(root);

        root.add(buildConnectionPanel(), BorderLayout.NORTH);
        root.add(buildMainArea(), BorderLayout.CENTER);
        root.add(buildInputPanel(), BorderLayout.SOUTH);
    }

    private JPanel buildConnectionPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        panel.add(new JLabel("Host:"));
        panel.add(hostField);
        panel.add(new JLabel("Port"));
        panel.add(portField);
        panel.add(new JLabel("Name:"));
        panel.add(usernameField);
        panel.add(connectButton);
        panel.add(new JLabel("Status:"));
        panel.add(statusBox);
        return panel;
    }

    private JSplitPane buildMainArea() {
        userListModel.addElement(EVERYONE_ITEM);
        userList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        userList.setSelectedIndex(0);
        userList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                Component comp = super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof RecipientItem item) {
                    setText(item.label());
                }
                putClientProperty("html.disable", Boolean.TRUE);
                return comp;
            }
        });
        JScrollPane userScroll = new JScrollPane(userList);
        userScroll.setBorder(BorderFactory.createTitledBorder("Online Users"));
        userScroll.setPreferredSize(new Dimension(190, 320));

        chatArea.setEditable(false);
        chatArea.setLineWrap(true);
        chatArea.setWrapStyleWord(true);
        chatArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));

        JScrollPane chatScroll = new JScrollPane(chatArea);
        chatScroll.setBorder(BorderFactory.createTitledBorder("Messages"));
        chatScroll.setPreferredSize(new Dimension(480, 320));

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, userScroll, chatScroll);
        splitPane.setResizeWeight(0.25);
        return splitPane;
    }

    private JPanel buildInputPanel() {
        JPanel panel = new JPanel(new BorderLayout(6, 0));
        panel.add(targetLabel, BorderLayout.WEST);
        panel.add(inputField, BorderLayout.CENTER);
        panel.add(sendButton, BorderLayout.EAST);
        return panel;
    }

    private void initListeners() {
        connectButton.addActionListener(e -> handleConnectOrDisconnect());
        usernameField.addActionListener(e -> handleConnectOrDisconnect());
        sendButton.addActionListener(e -> handleSend());
        sendButton.addActionListener(e -> handleSend());
        sendButton.addActionListener(e -> handleStatusChange());
        statusBox.addActionListener(e-> handleStatusChange());

        userList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateTargetLabel();
            }
        });
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                ChatClient active = client;
                if (active != null) {
                    active.disconnect();
                }
            }

        });

    }

    private void handleConnectOrDisconnect() {
        if (connecting) {
            return;
        }
        if (client != null && client.isConnected()) {
            client.disconnect();
            return;
        }

        String host = hostField.getText().trim();
        String portText = portField.getText().trim();
        String displayName = usernameField.getText().trim();

        if (host.isEmpty() || displayName.isEmpty()) {
            showError("Host and Name cannot be empty.");
            return;
        }

        int port;
        try {
            port = Integer.parseInt(portText);
            if (port < 1 || port > 65535) {
                showError("Port must be between 1 and 65535.");
                return;
            }
        } catch (NumberFormatException e) {
            showError("Port must be a valid number.");
            return;
        }
        User user = new User(UUID.randomUUID().toString(), displayName.toLowerCase(Locale.ROOT), displayName, "default.png", UserStatus.ONLINE);

        setConnectingControls();

        Thread.ofVirtual().name("ourchat-connect").start(() -> {
            AtomicReference<ChatClient> clientRef = new AtomicReference<>();
            ChatClient newClient = new ChatClient(host, port, packet -> SwingUtilities.invokeLater(() -> handlePacketOnEdt(clientRef.get(), packet)), reason -> SwingUtilities.invokeLater(() -> handleDisconnectOnEdt(clientRef.get(), reason)));
            clientRef.set(newClient);
            try {
                newClient.connect();
                SwingUtilities.invokeLater(() -> {
                    if (!isDisplayable()) {
                        newClient.disconnect();
                        return;
                    }
                    onConnectSuccess(newClient, user);
                    try {
                        newClient.login(user);
                    } catch (IllegalStateException ex) {
                        newClient.disconnect();
                        handleDisconnectOnEdt(newClient, ex.getMessage());
                    }
                });

            } catch (IOException | IllegalStateException ex) {
                newClient.disconnect();
                SwingUtilities.invokeLater(() -> onConnectFailure(ex.getMessage()));
            }
        });
    }

    private void onConnectSuccess(ChatClient newClient, User user) {
        this.client = newClient;
        this.currentUser = user;
        this.connecting = false;

        setTitle("OurChat - " + user.getDisplayName());
        hostField.setEnabled(false);
        portField.setEnabled(false);
        usernameField.setEnabled(false);
        connectButton.setText("Disconnect");
        hostField.setEnabled(true);

        updatingStatusUi = true;

        try {
            statusBox.setSelectedItem(UserStatus.ONLINE);
        } finally {
            updatingStatusUi = false;
        }
        statusBox.setEnabled(true);
        inputField.setEnabled(true);
        sendButton.setEnabled(true);
        inputField.requestFocusInWindow();

        appendLine("--- Connected as " + user.getDisplayName() + " ---");
    }

    private void onConnectFailure(String errorMessage) {
        this.connecting = false;
        setDisconnectedControls();
        showError("Could not connect: " + errorMessage);
    }

    private void handlePacketOnEdt(ChatClient source, Packet packet) {
        if (source != this.client) {
            return;
        }
        switch (packet.getType()) {
            case USER_LIST ->
                updateUserList(packet.getUsers());
            case CHAT ->
                appendChatMessage(packet.getMessage());
            case ERROR ->
                appendLine("[ERROR] " + packet.getErrorMessage());

            default -> {
            }

        }
    }

    private void handleDisconnectOnEdt(ChatClient source, String reason) {
        if (source != this.client) {
            return;
        }
        this.client = null;
        this.currentUser = null;
        this.connecting = false;
        displayNamesById.clear();
        
        setTitle("OurChat");
        userListModel.clear();
        userListModel.addElement(EVERYONE_ITEM);
        userList.setSelectedIndex(0);
        updateTargetLabel();
        setDisconnectedControls();
        
        appendLine("--- Disconnected: "+reason+" ---");        
    }
    private void handleSend() {
        if (client==null||!client.isConnected()||currentUser==null) {
            return;
        }
        String content = inputField.getText().trim();
        if (content.isEmpty()) {
            return;
        }
        
        RecipientItem target = userList.getSelectedValue();
        String recipientId = (target!=null)?target.userId():ALL_RECIPIENT_ID;
        
        client.sendChat(new Message(currentUser.getUserId(),recipientId,content));
        inputField.setText("");
        inputField.requestFocusInWindow();
    }
    
    private void handleStatusChange(){
        if (updatingStatusUi||client==null||!client.isConnected()||currentUser==null) {
            return;
        }
        UserStatus selected = (UserStatus) statusBox.getSelectedItem();
        if (selected!=null) {
            client.sendStatus(currentUser.getUserId(),selected);
        }
    }
    private void updateUserList(List<User> users) {
        if (users==null) {
            return;
        }
        RecipientItem previousSelection = userList.getSelectedValue();
        String previousId=(previousSelection!=null)?previousSelection.userId():ALL_RECIPIENT_ID;
        
        displayNamesById.clear();
        userListModel.clear();
        userListModel.addElement(EVERYONE_ITEM);
        
        int indexToSelect = 0;
        for (User u: users) {
            displayNamesById.put(u.getUserId(), u.getDisplayName());
            
            if (currentUser!=null&&u.getUserId().equals(currentUser.getUserId())) {
                continue;
            }
            userListModel.addElement(new RecipientItem(u.getUserId(),u.getDisplayName()+"["+u.getStatus()+"]"));
            if (u.getUserId().equals(previousId)) {
                indexToSelect=userListModel.getSize()-1;
            }
        }
        userList.setSelectedIndex(indexToSelect);
        updateTargetLabel();
    }
    private void updateTargetLabel() {
        RecipientItem selected = userList.getSelectedValue();
        if (selected ==null||ALL_RECIPIENT_ID.equals(selected.userId())) {
            targetLabel.setText("To: Everyone");
        }else{
            String name = displayNamesById.getOrDefault(selected.userId(), selected.label());
            targetLabel.setText("DM to: "+name);
        }
    }
    private void appendChatMessage(Message msg) {
        if (msg==null) {
            return;
        }
        String time = (msg.getTimeStamp()!=null)?msg.getTimeStamp().format(TIME_FORMAT):"--:--:--";
        String sender = formatUserName(msg.getSenderId());
        
        if (ALL_RECIPIENT_ID.equalsIgnoreCase(msg.getRecipientId())) {
            appendLine(String.format("[%s] %s: %s", time, sender, msg.getContent()));
        } else {
            String recipient=formatUserName(msg.getRecipientId());
            appendLine(String.format("[%s] [DM %s -> %s]: %s",time,sender,recipient,msg.getContent()));
        }
    }
    private String formatUserName(String userId){
        if (currentUser!=null&&currentUser.getUserId().equals(userId)) {
            return "You";
        }
        return displayNamesById.getOrDefault(userId, userId);
    }
    
    private void appendLine(String line) {
        chatArea.append(line+"\n");
        chatArea.setCaretPosition(chatArea.getDocument().getLength());
    }
    private void setConnectingControls() {
        connecting=true;
        hostField.setEnabled(false);
        portField.setEnabled(false);
        usernameField.setEnabled(false);
        connectButton.setText("Connecting...");
        connectButton.setEnabled(false);
        statusBox.setEnabled(false);
        inputField.setEnabled(false);
        sendButton.setEnabled(false);
    }
    
    private void setDisconnectedControls() {
        hostField.setEnabled(true);
        portField.setEnabled(true);
        usernameField.setEnabled(true);
        connectButton.setText("Connect");
        connectButton.setEnabled(true);
        statusBox.setEnabled(false);
        inputField.setEnabled(false);
        sendButton.setEnabled(false);
    }
    
    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "OurChat", HEIGHT, connectIcon);
    }
    
    public static void main(String[] args) {
        SwingUtilities.invokeLater(()->{
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                
            }
            new ChatWindow().setVisible(true);
        });
    }
    private static ImageIcon loadButtonIcon(String resourcePath, int maxSize) {
        URL url = ChatWindow.class.getResource(resourcePath);
        if (url==null) {
            System.err.println("[ChatWindow] Missing icon resource: "+ resourcePath);
            return null;
        }
        ImageIcon raw = new ImageIcon(url);
        int width = raw.getIconWidth();
        int height = raw.getIconHeight();
        if (width<=0||height<=0||(width<=maxSize&&height<=maxSize)) {
            return raw;
        }
        Image scaled = (width>=height)
                ? raw.getImage().getScaledInstance(maxSize, -1, Image.SCALE_SMOOTH):raw.getImage().getScaledInstance(-1, maxSize, Image.SCALE_SMOOTH);
        return new ImageIcon(scaled);
    }
    
    
    
    
    

}
