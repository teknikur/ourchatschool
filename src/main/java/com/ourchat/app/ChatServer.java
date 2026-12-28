/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.ourchat.app;
import java.util.concurrent.atomic.AtomicBoolean;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;


/**
 *
 * @author artur.berggard
 */
public class ChatServer {

    public static final int DEFAULT_PORT = 5555;
    
    private record ClientSession(User user, ClientHandler handler){
        ClientSession{
            Objects.requireNonNull(user, "user cannot be null!");
            Objects.requireNonNull(handler, "handler cannot be null!");
        }
    }

    private final int port;

    private final ConcurrentHashMap<String, ClientSession> sessions = new ConcurrentHashMap<>();

    public ChatServer(int port) {
        this.port = port;
    }

    public void start() {
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor(); 
                ServerSocket serverSocket = new ServerSocket(port)) {

            System.out.println("[ChatServer] Listening on port " + port + "...");
            while (!serverSocket.isClosed()) {
                Socket clientSocket = serverSocket.accept();
                System.out.println("[ChatServer] New connection from " + clientSocket.getRemoteSocketAddress());
                executor.submit(new ClientHandler(clientSocket, this));
            }
        } catch (IOException e) {
            System.err.println("[ChatServer] Server stopped: " + e.getMessage());
        }
    }

    public boolean registerClient(User user, ClientHandler handler) {
        Objects.requireNonNull(user, "User cannot be null");
        Objects.requireNonNull(handler, "Handler cannot be null");
        
        User snapshot = copyUser(user, user.getStatus());
        
        ClientSession existing = sessions.putIfAbsent(snapshot.getUserId(), new ClientSession(snapshot, handler));
        if (existing != null) {
            return false;

        }
        System.out.println("[ChatServer] User logged in: " + snapshot.getUsername() + " (" + snapshot.getUserId()+")");
        broadcastUserList();
        return true;
    }

    public void removeClient(String userId, ClientHandler handler) {
        if (userId == null ||handler==null) {
            return;

        }
        AtomicBoolean removed = new AtomicBoolean(false);
        sessions.computeIfPresent(userId, (id,session)->{
            if (session.handler()==handler) {
                removed.set(true);
                return null;
            }
            return session;
        });
        if (removed.get()) {
            System.out.println("[ChatServer] User disconnected: " + userId);
            broadcastUserList();
        }
    }

    public void routeChat(Packet packet) {
        Message msg = packet.getMessage();
        if (msg == null||msg.getRecipientId()==null||msg.getSenderId()==null) {
            return;
        }
        String wireJson = PacketSerializer.serialize(packet);
        if ("ALL".equalsIgnoreCase(msg.getRecipientId())) {
            sessions.values().forEach(session->session.handler().sendJson(wireJson));
            return;
        }
        ClientSession recipient = sessions.get(msg.getRecipientId());
        ClientSession sender = sessions.get(msg.getSenderId());
        
        if (recipient!=null) {
            recipient.handler().sendJson(wireJson);
            
            if (sender!=null&&!msg.getSenderId().equals(msg.getRecipientId())) {
                sender.handler().sendJson(wireJson);
            }
            
        }else if(sender != null){
            String errorJson=PacketSerializer.serialize(
                    Packet.error("User '"+msg.getRecipientId()+ "' is currently offline!")
            );
            sender.handler().sendJson(errorJson);
        }
    }
    public void updateUserStatus(String userId, UserStatus newStatus){
        Objects.requireNonNull(newStatus,"newStatus cannot be null");
        if (userId==null) {
            return;
        }
        AtomicBoolean updated = new AtomicBoolean(false);
        
        sessions.computeIfPresent(userId, (id,session)->{
            User current = session.user();
            if (current.getStatus()==newStatus) {
                return session;
            }
            updated.set(true);
            return new ClientSession(copyUser(current, newStatus), session.handler());
        });
        if (updated.get()) {
            broadcastUserList();
            
        }
    }
    public void broadcastUserList(){
        List<User> activeUsers = sessions.values().stream().map(ClientSession::user).toList();
        String wireJson=PacketSerializer.serialize(Packet.userList(activeUsers));
        sessions.values().forEach(session->session.handler().sendJson(wireJson));
        
    }
    private static User copyUser(User source, UserStatus status){
        return new User(
                    source.getUserId(),
                    source.getUsername(),
                    source.getDisplayName(),
                    source.getAvatar(),
                    status
        );
    }
    public static void main(String[] args){
        new ChatServer(DEFAULT_PORT).start();
    }
}
