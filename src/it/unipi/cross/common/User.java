package it.unipi.cross.common;

import java.net.InetAddress;
import java.util.concurrent.atomic.AtomicBoolean;


// Represents a registered user including login state and conctact information ( for UDP notifications )

public class User {
    private final String username;
    private final String password;
    private final AtomicBoolean isLogged = new AtomicBoolean(false);

    // network details for UDP notifications
    private InetAddress clientUdpAddress;
    private int clientUdpPort;

    public User (String username, String password){
        this.username = username;
        this.password = password;
    }

    // getters
    public String getUsername(){
        return username;
    }

    public String getPassword(){
        return password;
    }

    // chekc login status thread-safely
    public boolean isLogged(){
        return isLogged.get();
    }

    public boolean setLogged(boolean state) {
        return isLogged.getAndSet(state);
    }

    public boolean checkPassword(String candidatePassword){
        return this.password.equals(candidatePassword);
    }

    // set network details for UDP notifications

    public synchronized  void setClientUdpDetails (InetAddress address, int port){
        this.clientUdpAddress = address;
        this.clientUdpPort = port;
    }

    public synchronized InetAddress getClientUdpAddress(){
        return clientUdpAddress;
    }

    public synchronized int getClientUdpPort(){
        return clientUdpPort;
    }

}