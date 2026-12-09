package br.com.duotune.model;

import br.com.duotune.model.enums.MultiTuneGroupStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Entity
@Table(name = "multitune_groups")
public class MultiTuneGroup {
    public static final int MIN_PARTICIPANTS = 3;
    public static final int MAX_PARTICIPANTS = 10;
    public static final long INVITE_EXPIRATION_HOURS = 24L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_user_id", nullable = false)
    private User createdBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MultiTuneGroupStatus status = MultiTuneGroupStatus.FORMING;

    @Column(name = "invite_code", nullable = false, unique = true, length = 64)
    private String inviteCode;

    @Column(name = "invite_expires_at", nullable = false)
    private Instant inviteExpiresAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "activated_at")
    private Instant activatedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @OneToMany(mappedBy = "group", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("joinedAt ASC, id ASC")
    private List<MultiTuneGroupMember> members = new ArrayList<>();

    public MultiTuneGroup() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public User getCreatedBy() { return createdBy; }
    public void setCreatedBy(User createdBy) { this.createdBy = createdBy; }
    public MultiTuneGroupStatus getStatus() { return status; }
    public void setStatus(MultiTuneGroupStatus status) { this.status = status; }
    public String getInviteCode() { return inviteCode; }
    public void setInviteCode(String inviteCode) { this.inviteCode = inviteCode; }
    public Instant getInviteExpiresAt() { return inviteExpiresAt; }
    public void setInviteExpiresAt(Instant inviteExpiresAt) { this.inviteExpiresAt = inviteExpiresAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getActivatedAt() { return activatedAt; }
    public void setActivatedAt(Instant activatedAt) { this.activatedAt = activatedAt; }
    public Instant getClosedAt() { return closedAt; }
    public void setClosedAt(Instant closedAt) { this.closedAt = closedAt; }
    public List<MultiTuneGroupMember> getMembers() { return members; }

    public boolean isActive() {
        return status == MultiTuneGroupStatus.ACTIVE;
    }

    public boolean isClosed() {
        return status == MultiTuneGroupStatus.CLOSED;
    }

    public boolean isFull() {
        return members.size() >= MAX_PARTICIPANTS;
    }

    public boolean hasMinimumParticipants() {
        return members.size() >= MIN_PARTICIPANTS;
    }

    public boolean hasValidParticipantCount() {
        return members.size() >= MIN_PARTICIPANTS && members.size() <= MAX_PARTICIPANTS;
    }

    public boolean isInviteCodeExpired(Instant now) {
        return inviteExpiresAt == null || !now.isBefore(inviteExpiresAt);
    }

    public boolean containsUser(Long userId) {
        if (userId == null) return false;
        return members.stream().anyMatch(member -> Objects.equals(member.getUser().getId(), userId));
    }

    public void rotateInviteCode(String newCode, Instant now) {
        this.inviteCode = newCode;
        this.inviteExpiresAt = now.plus(INVITE_EXPIRATION_HOURS, ChronoUnit.HOURS);
    }

    public MultiTuneGroupMember addMember(User user, Instant joinedAt) {
        MultiTuneGroupMember member = new MultiTuneGroupMember(this, user, joinedAt);
        members.add(member);
        refreshStatus(joinedAt);
        return member;
    }

    public boolean removeMember(Long userId, Instant now) {
        boolean removed = members.removeIf(member -> Objects.equals(member.getUser().getId(), userId));
        if (removed) {
            refreshStatus(now);
        }
        return removed;
    }

    public void refreshStatus(Instant now) {
        if (members.isEmpty()) {
            this.status = MultiTuneGroupStatus.CLOSED;
            this.closedAt = now;
        } else if (members.size() >= MIN_PARTICIPANTS) {
            this.status = MultiTuneGroupStatus.ACTIVE;
            if (this.activatedAt == null) {
                this.activatedAt = now;
            }
        } else {
            this.status = MultiTuneGroupStatus.FORMING;
        }
    }
}
