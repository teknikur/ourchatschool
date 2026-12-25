/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.ourchat.app;

/**
 *
 * @author artur.berggard
 */
public class User {

    private final String userId, username;
    private String displayName, avatar;
    private UserStatus status;

    public User(String userId, String username, String displayName, String avatar, UserStatus status) {
        this.userId = userId;
        this.username = username;
        this.displayName = displayName;
        this.avatar = avatar;
        this.status = (status != null) ? status : UserStatus.OFFLINE;
    }

    public String getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getAvatar() {
        return avatar;
    }

    public void setStatus(UserStatus status) {
        if (status != null) {
            this.status = status;
        }

    }

    public UserStatus getStatus() {
        return status;
    }

    @Override
    public String toString() {
        return "userId: "+userId+"\n"+ displayName + "(@" + username + ") [" + status + "]";
    }
}
