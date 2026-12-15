package edu.lab18;

import jakarta.persistence.*;

@Entity
@Table(name = "players")
class Player {
    @Id @GeneratedValue
    Long id;

    @Column(nullable = false, unique = true, length = 20)
    String name;

    @Column(nullable = false, length = 100)
    String passwordHash;

    protected Player() {}

    Player(String name, String passwordHash) {
        this.name = name;
        this.passwordHash = passwordHash;
    }
}
