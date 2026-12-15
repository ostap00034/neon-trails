package edu.lab18;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="neon_matches")
class FinishedMatch {
    @Id String id;
    String names;
    String participants;
    long winner;
    Instant finishedAt;
    @Column(length=22000) String tape;
}
