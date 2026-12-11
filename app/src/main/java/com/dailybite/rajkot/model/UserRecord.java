package com.dailybite.rajkot.model;

public class UserRecord {
    public final int id;
    public final String name;
    public final String email;
    public final String phone;
    public final String address;
    public final String authProvider;

    public UserRecord(int id, String name, String email, String phone, String address, String authProvider) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.address = address;
        this.authProvider = authProvider;
    }
}
