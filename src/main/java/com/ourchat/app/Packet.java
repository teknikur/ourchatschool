/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.ourchat.app;

import java.util.List;
import java.util.Objects;

/**
 *
 * @author artur.berggard
 */
public class Packet {
    private final PacketType type;
    private final String senderId;
    private final Message message;
    private final User user;
    private final UserStatus status;
    private final List<User> users;
    private final String errorMessage;
    
    private Packet(PacketType type, String senderId, Message message, User user, UserStatus status, List<User> users, String errorMessage){
        this.type = Objects.requireNonNull(type, "PacketType cannot be null");
        this.senderId = senderId;
        this.message = message;
        this.user = user;
        this.status = status;
        this.users = (users!=null)?List.copyOf(users) : null;
        this.errorMessage = errorMessage;
    }
    public static Packet chat(Message message){
        Objects.requireNonNull(message, "Message cannot be null");
        return new Packet(PacketType.CHAT, message.getSenderId(), message, null, null, null, null);
    }
    public static Packet login(User user){
        Objects.requireNonNull(user, "User cannot be null");
        return new Packet(PacketType.LOGIN, user.getUserId(),null,user,null,null,null);
    }
    public static Packet status(String senderId, UserStatus status){
        Objects.requireNonNull(senderId, "SenderId cannot be null");
        Objects.requireNonNull(status,"Status cannot be null");
        return new Packet(PacketType.STATUS, senderId, null, null, status, null, null);
    }
    public static Packet userList(List<User> users){
        Objects.requireNonNull(users, "Users cannot be null");
        return new Packet(PacketType.USER_LIST, null, null, null, null, users, null);
    }
    public static Packet error(String errorMessage){
        Objects.requireNonNull(errorMessage, "errorMessage cannot be null");
        return new Packet(PacketType.ERROR, null, null, null, null, null, errorMessage);
    }
    
    public PacketType getType(){
        return type;
    }
    public String getSenderId(){
        return senderId;
    }
    public Message getMessage(){
        return message;
    }
    public User getUser(){
        return user;
    }
    public UserStatus getStatus(){
        return status;
    }
    public List<User> getUsers(){
        return users;
    }
    public String getErrorMessage(){
        return errorMessage;
    }
}
