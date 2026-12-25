/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 */
package com.ourchat.app;

import java.util.List;

/**
 *
 * @author artur.berggard
 */
public class OurChat {

    public static void main(String[] args) {
        User recipient = new User("u1", "art", "Art", "default.png", UserStatus.ONLINE);
        User sender = new User("u2", "swiftvexu", "Swiftvexu", "default.png", UserStatus.DO_NOT_DISTURB);
        System.out.println(recipient.toString() + "\n" + sender.toString());
        
        Message orginalMsg = new Message(
                recipient.getUserId(),
                sender.getUserId(),
                "Line 1: Hello \"Swiftvexu\"!\nLine 2: Testing single-line JSON framing."
        );
        Packet outgoingPacket = Packet.chat(orginalMsg);
        
        String wireJson=PacketSerializer.serialize(outgoingPacket);
        System.out.println("Wire JSON (1 line):"+wireJson);
        
        Packet incomingPacket = PacketSerializer.deserialize(wireJson);
        Message reconstructedMsg = incomingPacket.getMessage();
        
        System.out.println("\n--- Reconstructed Packet ---");
        System.out.println("Packet Type: "+incomingPacket.getType());
        System.out.println("Message ID: "+reconstructedMsg.getMessageId());
        System.out.println("Formatted: "+reconstructedMsg);
        
        Packet userListPacket = Packet.userList(List.of(sender, recipient));
        System.out.println("\nUser List JSON: "+PacketSerializer.serialize(userListPacket));
        
        recipient.setStatus(UserStatus.AWAY);
        System.out.println("Sender: " + sender);
        System.out.println("Recipient: " + recipient);

        Message directMessage = new Message(
                sender.getUserId(),
                recipient.getUserId(),
                "Hey Art, wanna play some games?"
        );
        Message broadcastMessage = new Message(
                sender.getUserId(),
                "ALL",
                "Welcome... To OurChat!"
        );
        System.out.println("\n===GENERATED MESSAGES===");
        System.out.println(directMessage);
        System.out.println("Generated UUID: "+directMessage.getMessageId());
        System.out.println(broadcastMessage);
    }
}
