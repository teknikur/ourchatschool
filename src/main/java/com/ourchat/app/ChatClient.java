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
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 *
 * @author artur.berggard
 */
public class ChatClient implements AutoCloseable {

    private final String host;
    private final int port;
    private final Consumer<Packet> onPacketReceived;
    private final Consumer<String> onDisconnected;

    private final Object writeLock = new Object();

    private final AtomicBoolean connected = new AtomicBoolean(false);
    private volatile Socket socket;
    private PrintWriter out;

    public ChatClient(String host, int port, Consumer<Packet> onPacketReceived, Consumer<String> onDisconnected) {
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("host cannot be null or blank");
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("port must be between 1 and 65535");
        }
        this.host = host;
        this.port = port;
        this.onPacketReceived = Objects.requireNonNull(onPacketReceived, "onPacketReceived cannot be null!");
        this.onDisconnected = Objects.requireNonNull(onDisconnected, "onDisconnected cannot be null!");
    }

    public void connect() throws IOException {
        if (!connected.compareAndSet(false, true)) {
            throw new IllegalStateException("The client is already connected.");
        }
        try {
            Socket newSocket = new Socket(host, port);
            this.socket = newSocket;

            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(newSocket.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter writer = new PrintWriter(
                    new OutputStreamWriter(newSocket.getOutputStream(), StandardCharsets.UTF_8));
            synchronized (writeLock) {
                this.out = writer;
            }
            Thread.ofVirtual().name("ourchat-client-listener").start(() -> listenLoop(newSocket, reader));
        } catch (IOException e) {
            connected.set(false);
            closeSocketQuietly();
            throw e;
        }
    }

    private void listenLoop(Socket activeSocket, BufferedReader reader) {
        String disconnectReason = "Server closed the connection.";
        try (activeSocket; reader) {
            String line;
            while ((line = reader.readLine()) != null) {
                try {
                    Packet packet = PacketSerializer.deserialize(line);
                    onPacketReceived.accept(packet);
                } catch (JsonParseException e) {
                    System.err.println("[ChatClient] Ignored the malformed packet: " + e.getMessage());
                }
            }
        } catch (IOException e) {
            disconnectReason = "Connection error: " + e.getMessage();
        } finally {
            handleDisconnect(disconnectReason);
        }
    }

    public void login(User user) {
        sendPacket(Packet.login(user));
    }

    public void sendChat(Message message) {
        sendPacket(Packet.chat(message));
    }

    public void sendStatus(String senderId, UserStatus status) {
        sendPacket(Packet.status(senderId, status));
    }

    public void sendPacket(Packet packet) {
        Objects.requireNonNull(packet, "The packet cannot be null.");
        if (!connected.get()) {
            throw new IllegalStateException("Cannot send the packet while disconnected.");

        }
        String json = PacketSerializer.serialize(packet);
        boolean writeFailed;

        synchronized (writeLock) {
            if (out == null) {
                throw new IllegalStateException("The output stream is not available.");

            }
            out.println(json);
            writeFailed = out.checkError();
        }
        if (writeFailed) {
            handleDisconnect("Failed to send the data (broken connection) please try again later.");
        }
    }

    public boolean isConnected() {
        return connected.get();
    }

    public void disconnect() {
        handleDisconnect("Disconnected by client itself.");
    }

    @Override
    public void close() {
        disconnect();
    }

    private void handleDisconnect(String reason) {
        if (!connected.compareAndSet(true, false)) {
            return;
        }
        synchronized (writeLock) {
            this.out = null;
        }
        closeSocketQuietly();
        onDisconnected.accept(reason);
    }

    private void closeSocketQuietly() {
        Socket toClose = this.socket;
        this.socket = null;
        if (toClose != null && !toClose.isClosed()) {
            try {
                toClose.close();
            } catch (IOException ignored) {
            }
        }

    }
}
