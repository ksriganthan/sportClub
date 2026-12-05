package org.fhnw.sport.sportclub.User;

import jakarta.persistence.*;

/** Benutzer der Anwendung. Das Passwort wird nur als Hash (BCrypt) gespeichert. */
@Entity
@Table(name = "AppUser") // "User" ist in H2 ein reserviertes Wort
public class AppUser {
    @Id
    @GeneratedValue
    @Column(name = "User ID")
    private Integer userID;
    @Column(name = "Username", nullable = false, unique = true)
    private String username;
    @Column(name = "Password Hash", nullable = false)
    private String passwordHash;
    @Enumerated(EnumType.STRING)
    @Column(name = "Role", nullable = false)
    private Role role;

    public AppUser(String username, String passwordHash, Role role) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    public AppUser() {
    }

    public Integer getUserID() {
        return userID;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }
}
