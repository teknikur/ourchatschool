/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.ourchat.app;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 *
 * @author artur.berggard
 */
public class TwoClientTest {

    private static final int TEST_PORT = 5556;

    public static void main(String[] args) throws IOException, InterruptedException {
        Thread.ofVirtual().name("test-chat-server").start(() -> new ChatServer(TEST_PORT).start());
        Thread.sleep(300);
        User user1 = new User("u1", "userone", "UserOne", "default.png", UserStatus.ONLINE);
        User user2 = new User("u2", "usertwo", "UserTwo", "default.png", UserStatus.DO_NOT_DISTURB);

        CountDownLatch uOneSawBothOnline = new CountDownLatch(1);
        CountDownLatch uTwoSawBothOnline = new CountDownLatch(1);
        CountDownLatch uOneGotBroadcast = new CountDownLatch(1);
        CountDownLatch uTwoGotBroadcast = new CountDownLatch(1);
        CountDownLatch uOneGotDm = new CountDownLatch(1);
        CountDownLatch uTwoGotDmEcho = new CountDownLatch(1);
        CountDownLatch uTwoSawAway = new CountDownLatch(1);
        CountDownLatch uOneGotOfflineError = new CountDownLatch(1);
        CountDownLatch uOneSawDisconnect = new CountDownLatch(1);

        AtomicBoolean uTwoDisconnecting = new AtomicBoolean(false);

        try (ChatClient uOneClient = new ChatClient(
                "localhost",
                TEST_PORT,
                packet -> {
                    System.out.println("[UserOne recieved] " + formatPacket(packet));
                    List<User> users = packet.getUsers();
                    Message msg = packet.getMessage();
                    if (packet.getType() == PacketType.USER_LIST && users != null) {
                        if (users.size() == 2) {
                            uOneSawBothOnline.countDown();
                        } else if (uTwoDisconnecting.get() && users.size() == 1) {
                            uOneSawDisconnect.countDown();
                        }
                    } else if (packet.getType() == PacketType.CHAT && msg != null) {
                        if ("ALL".equals(msg.getRecipientId())) {
                            uOneGotBroadcast.countDown();
                        } else if ("u1".equals(msg.getRecipientId())) {
                            uOneGotDm.countDown();
                        }
                    } else if (packet.getType() == PacketType.ERROR && packet.getErrorMessage() != null && packet.getErrorMessage().contains("u999")) {
                        uOneGotOfflineError.countDown();
                    }
                },
                reason -> System.out.println("[UserOne disconnected] " + reason)
        ); ChatClient uTwoClient = new ChatClient(
                "localhost",
                TEST_PORT,
                packet -> {
                    System.out.println("[UserTwo recieved] " + formatPacket(packet));
                    List<User> users = packet.getUsers();
                    Message msg = packet.getMessage();

                    if (packet.getType() == PacketType.USER_LIST && users != null) {
                        if (users.size() == 2) {
                            uTwoSawBothOnline.countDown();
                        }
                        boolean uOneIsAway = users.stream().anyMatch(u -> "u1".equals(u.getUserId()) && u.getStatus() == UserStatus.AWAY);
                        if (uOneIsAway) {
                            uTwoSawAway.countDown();
                        }
                    } else if (packet.getType() == PacketType.CHAT && msg != null) {
                        if ("ALL".equals(msg.getRecipientId())) {
                            uTwoGotBroadcast.countDown();
                        } else if ("u1".equals(msg.getRecipientId())) {
                            uTwoGotDmEcho.countDown();
                        }
                    }
                },
                reason -> System.out.println("[UserTwo disconnected] " + reason)
        )) {
            uOneClient.connect();
            uTwoClient.connect();
            uOneClient.login(user1);
            uTwoClient.login(user2);
            awaitLatch(uOneSawBothOnline, "UserOne sees both users online!");
            awaitLatch(uTwoSawBothOnline, "UserTwo sees both users online!");

            uOneClient.sendChat(new Message(user1.getUserId(), "ALL", "Hello everyone!"));
            awaitLatch(uOneGotBroadcast, "UserOne receives own broadcast!");
            awaitLatch(uTwoGotBroadcast, "UserTwo receives broadcast!");

            uTwoClient.sendChat(new Message(user2.getUserId(), user1.getUserId(), "Hey UserOne, this is a test message!!!"));
            awaitLatch(uOneGotDm, "UserOne receives DM (Direct Message)");
            awaitLatch(uTwoGotDmEcho, "UserTwo receives DM echo");

            uOneClient.sendStatus(user1.getUserId(), UserStatus.AWAY);
            awaitLatch(uTwoSawAway, "UserTwo sees UserOne's switch to AWAY");

            uOneClient.sendChat(new Message(user1.getUserId(), "u999", "Anyone there? (TEST)"));
            awaitLatch(uOneGotOfflineError, "UserOne receives ERROR for offline recipient");

            uTwoDisconnecting.set(true);
            uTwoClient.disconnect();
            awaitLatch(uOneSawDisconnect, "UserOne sees the updated USER_LIST (user list) after UserTwo disconnects");

            System.out.println("\n===ALL CHECKS PASSED===");
        }

    }
    private static void awaitLatch(CountDownLatch latch, String checkName) throws InterruptedException{
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("Timed out waiting for: "+checkName);
        }
        System.out.println("[PASS] "+checkName);
    }
    private static String formatPacket(Packet packet){
        return switch (packet.getType()){
            case CHAT -> "CHAT " + packet.getMessage();
            case USER_LIST -> "USER_LIST ("+(packet.getUsers()!=null?packet.getUsers().size():0)+" users)";
            case ERROR -> "ERROR "+packet.getErrorMessage();
            default -> packet.getType().name();
        };
    }
}
