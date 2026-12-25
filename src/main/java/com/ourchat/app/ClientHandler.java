/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.ourchat.app;

import com.google.gson.JsonParseException;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 *
 * @author artur.berggard
 */
public class ClientHandler implements Runnable {

    private final Socket socket;
    private final ChatServer server;
    private final Object writeLock = new Object();

    private PrintWriter out;

    private volatile User user;

    public ClientHandler(Socket socket, ChatServer server) {
        this.socket = Objects.requireNonNull(socket, "Socket cannot be null");
        this.server = Objects.requireNonNull(server, "Socket cannot be null");
    }

    @Override
    public void run() {
        try (socket;
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8)); PrintWriter writer = new PrintWriter(
                        new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true)) {
            synchronized (writeLock) {
                this.out = writer;
            }

            String line;

            while ((line = in.readLine()) != null) {
                handleIncomingLine(line);
            }
        } catch (IOException e) {
            System.out.println("[ClientHandler] Connection lost for " + (user != null ? user.getUsername() : socket.getRemoteSocketAddress() + ": " + e.getMessage()));
        } finally {
            synchronized (writeLock) {
                this.out = null;
            }
            if (user != null) {
                server.removeClient(user.getUserId(), this);
            }
        }

    }

    private void handleIncomingLine(String line) {
        Packet packet;
        try {
            packet = PacketSerializer.deserialize(line);
        } catch (JsonParseException e) {
            sendPacket(Packet.error("Invalid packet format: " + e.getMessage()));
            return;
        }
        if (packet.getType() != PacketType.LOGIN && this.user == null) {
            sendPacket(Packet.error("Unauthorized: send a LOGIN packet first."));
            return;
        }
        switch (packet.getType()) {
            case LOGIN ->
                handleLogin(packet);
            case CHAT ->
                handleChat(packet);
            case STATUS ->
                handleStatus(packet);
            default ->
                sendPacket(Packet.error("Unsupported client packet  type: " + packet.getType()));
        }
    }

    private void handleLogin(Packet packet) {
        if (this.user != null) {
            sendPacket(Packet.error("Already logged in as " + this.user.getUsername()));
            return;
        }
        User incomingUser = packet.getUser();
        if (incomingUser == null) {
            sendPacket(Packet.error("LOGIN packet was missing user payload"));
            return;
        }
        this.user=incomingUser;
        if (!server.registerClient(incomingUser, this)) {
            this.user = null;
            sendPacket(Packet.error("User ID '" + incomingUser.getUserId() + "' is already online."));
        }
    }

    private void handleChat(Packet packet) {
        Message msg = packet.getMessage();
        if (msg == null) {
            sendPacket(Packet.error("CHAT packet was missing message payload. Try again later."));
            return;
        }
        if (!this.user.getUserId().equals(msg.getSenderId())) {
            sendPacket(Packet.error("Sender ID mismatch: cannot be equal to your own UserID"));
            return;
        }
        server.routeChat(packet);
    }

    private void handleStatus(Packet packet) {
        if (packet.getStatus() == null) {
            sendPacket(Packet.error("STATUS packet was missing status payload."));
            return;
        }
        server.updateUserStatus(this.user.getUserId(), packet.getStatus());
    }

    public void sendJson(String json) {
        synchronized (writeLock) {
            if (out != null) {
                out.println(json);
            }
        }
    }

    private void sendPacket(Packet packet) {
        sendJson(PacketSerializer.serialize(packet));
    }

    public User getUser() {
        return user;
    }
}
