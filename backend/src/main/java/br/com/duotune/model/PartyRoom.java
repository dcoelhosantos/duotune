package br.com.duotune.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "party_rooms")
public class PartyRoom {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dj_user_id", nullable = false)
    private User dj;

    @Column(name = "join_code", nullable = false, unique = true, length = 64)
    private String joinCode;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt = Instant.now();

    @Column(name = "closed_at")
    private Instant closedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public User getDj() { return dj; }
    public void setDj(User dj) { this.dj = dj; }
    public String getJoinCode() { return joinCode; }
    public void setJoinCode(String joinCode) { this.joinCode = joinCode; }
    public boolean isActive() { return active; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getClosedAt() { return closedAt; }

    public void close() {
        active = false;
        closedAt = Instant.now();
    }
}
