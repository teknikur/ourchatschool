/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Enum.java to edit this template
 */
package com.ourchat.app;

/**
 *
 * @author artur.berggard
 */
public enum UserStatus {
    ONLINE("Online"),
    DO_NOT_DISTURB("Do not disturb"),
    AWAY("Away"),
    OFFLINE("Offline");
    private final String label;
    
    UserStatus(String label){
        this.label = label;
    }
    public String getLabel(){
        return label;   
    }
    @Override
    public String toString(){
        return label;
    }
}
