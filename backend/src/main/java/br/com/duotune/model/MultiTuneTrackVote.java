package br.com.duotune.model;

import br.com.duotune.model.enums.TrackVoteChoice;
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
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(
        name = "multitune_track_votes",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_multitune_track_vote_proposal_user",
                columnNames = { "proposal_id", "user_id" }))
public class MultiTuneTrackVote {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "proposal_id", nullable = false)
    private MultiTuneTrackProposal proposal;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TrackVoteChoice choice;

    @Column(name = "voted_at", nullable = false)
    private Instant votedAt;

    protected MultiTuneTrackVote() {}

    public MultiTuneTrackVote(
            MultiTuneTrackProposal proposal,
            User user,
            TrackVoteChoice choice,
            Instant votedAt) {
        this.proposal = proposal;
        this.user = user;
        this.choice = choice;
        this.votedAt = votedAt;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public MultiTuneTrackProposal getProposal() { return proposal; }
    public User getUser() { return user; }
    public TrackVoteChoice getChoice() { return choice; }
    public Instant getVotedAt() { return votedAt; }

    public void updateChoice(TrackVoteChoice choice, Instant votedAt) {
        this.choice = choice;
        this.votedAt = votedAt;
    }
}
