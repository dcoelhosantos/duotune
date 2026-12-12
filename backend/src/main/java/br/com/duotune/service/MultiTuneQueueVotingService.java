package br.com.duotune.service;

import br.com.duotune.dto.MultiTuneVotingDtos.CastTrackVoteRequest;
import br.com.duotune.dto.MultiTuneVotingDtos.CreateTrackProposalRequest;
import br.com.duotune.dto.MultiTuneVotingDtos.TrackProposalInfo;
import br.com.duotune.exception.ApplicationException;
import br.com.duotune.exception.BusinessException;
import br.com.duotune.exception.ErrorType;
import br.com.duotune.framework.model.ParticipantGroup;
import br.com.duotune.framework.policy.ParticipantLinkPolicy;
import br.com.duotune.model.MultiTuneGroup;
import br.com.duotune.model.MultiTuneTrackProposal;
import br.com.duotune.model.MultiTuneTrackVote;
import br.com.duotune.model.User;
import br.com.duotune.model.enums.TrackProposalStatus;
import br.com.duotune.model.enums.TrackVoteChoice;
import br.com.duotune.port.music.TrackCatalog;
import br.com.duotune.repository.MultiTuneGroupRepository;
import br.com.duotune.repository.MultiTuneTrackProposalRepository;
import br.com.duotune.repository.MultiTuneTrackVoteRepository;
import br.com.duotune.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(name = "framework.instance", havingValue = "multitune")
public class MultiTuneQueueVotingService {
    private static final String SPOTIFY_TRACK_ID_PATTERN = "[A-Za-z0-9]{22}";

    private final MultiTuneTrackProposalRepository proposals;
    private final MultiTuneTrackVoteRepository votes;
    private final MultiTuneGroupRepository groups;
    private final UserRepository users;
    private final ParticipantLinkPolicy participantLinks;
    private final TrackCatalog trackCatalog;
    private final RoomService roomService;
    private final Clock clock;

    @Autowired
    public MultiTuneQueueVotingService(
            MultiTuneTrackProposalRepository proposals,
            MultiTuneTrackVoteRepository votes,
            MultiTuneGroupRepository groups,
            UserRepository users,
            ParticipantLinkPolicy participantLinks,
            TrackCatalog trackCatalog,
            RoomService roomService) {
        this(proposals, votes, groups, users, participantLinks, trackCatalog, roomService, Clock.systemUTC());
    }

    public MultiTuneQueueVotingService(
            MultiTuneTrackProposalRepository proposals,
            MultiTuneTrackVoteRepository votes,
            MultiTuneGroupRepository groups,
            UserRepository users,
            ParticipantLinkPolicy participantLinks,
            TrackCatalog trackCatalog,
            RoomService roomService,
            Clock clock) {
        this.proposals = proposals;
        this.votes = votes;
        this.groups = groups;
        this.users = users;
        this.participantLinks = participantLinks;
        this.trackCatalog = trackCatalog;
        this.roomService = roomService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<TrackProposalInfo> list(String email, TrackProposalStatus status) {
        User currentUser = user(email);
        MultiTuneGroup group = requireActiveGroup(currentUser.getId());
        ParticipantGroup participantGroup = requireParticipantGroup(currentUser.getId(), group.getId());
        int onlineCount = roomService.onlineMemberCount(participantGroup);
        int requiredVotes = requiredVotesFor(onlineCount);

        List<MultiTuneTrackProposal> items = status == null
                ? proposals.findByGroup_IdOrderByCreatedAtDesc(group.getId())
                : proposals.findByGroup_IdAndStatusOrderByCreatedAtAsc(group.getId(), status);

        return items.stream()
                .map(proposal -> toInfo(proposal, proposal.getVotes(), group, currentUser.getId(),
                        onlineCount, requiredVotes, proposal.getStatus(), proposal.getResolvedAt()))
                .toList();
    }

    @Transactional
    public TrackProposalInfo propose(String email, CreateTrackProposalRequest payload) {
        User currentUser = user(email);
        MultiTuneGroup activeGroup = requireActiveGroup(currentUser.getId());
        ParticipantGroup participantGroup = requireParticipantGroup(currentUser.getId(), activeGroup.getId());
        requireOnlineInRoom(activeGroup.getId(), currentUser.getId(),
                "Entre na sala musical para sugerir músicas na votação.");

        String trackId = payload == null || payload.trackId() == null ? "" : payload.trackId().trim();
        if (!trackId.matches(SPOTIFY_TRACK_ID_PATTERN)) {
            throw new BusinessException("INVALID_DATA", "Música inválida.");
        }
        if (proposals.existsByGroup_IdAndTrackIdAndStatus(
                activeGroup.getId(), trackId, TrackProposalStatus.PENDING)) {
            throw new BusinessException("TRACK_PROPOSAL_ALREADY_PENDING",
                    "Essa música já está em votação na sala.");
        }

        TrackCatalog.Track canonicalTrack = trackCatalog.track(email, trackId);

        MultiTuneGroup lockedGroup = groups.findByIdForUpdate(activeGroup.getId())
                .filter(g -> g.isActive() && g.hasValidParticipantCount() && g.containsUser(currentUser.getId()))
                .orElseThrow(() -> new ApplicationException(ErrorType.CONFLICT,
                        participantLinks.groupChangedMessage()));

        if (proposals.existsByGroup_IdAndTrackIdAndStatus(
                lockedGroup.getId(), trackId, TrackProposalStatus.PENDING)) {
            throw new BusinessException("TRACK_PROPOSAL_ALREADY_PENDING",
                    "Essa música já está em votação na sala.");
        }

        Instant now = clock.instant();
        MultiTuneTrackProposal proposal = proposals.save(new MultiTuneTrackProposal(
                lockedGroup,
                currentUser,
                canonicalTrack.id(),
                canonicalTrack.title(),
                canonicalTrack.artist(),
                canonicalTrack.imageUrl(),
                canonicalTrack.durationMs(),
                now));

        MultiTuneTrackVote initialVote = votes.saveAndFlush(
                new MultiTuneTrackVote(proposal, currentUser, TrackVoteChoice.APPROVE, now));

        int onlineCount = roomService.onlineMemberCount(participantGroup);
        int requiredVotes = requiredVotesFor(onlineCount);
        return toInfo(proposal, List.of(initialVote), lockedGroup, currentUser.getId(),
                onlineCount, requiredVotes, TrackProposalStatus.PENDING, null);
    }

    @Transactional
    public TrackProposalInfo vote(String email, Long proposalId, CastTrackVoteRequest payload) {
        if (payload == null || payload.choice() == null) {
            throw new BusinessException("INVALID_DATA", "Informe seu voto (APPROVE ou REJECT).");
        }
        User currentUser = user(email);
        MultiTuneGroup activeGroup = requireActiveGroup(currentUser.getId());
        ParticipantGroup participantGroup = requireParticipantGroup(currentUser.getId(), activeGroup.getId());
        requireOnlineInRoom(activeGroup.getId(), currentUser.getId(),
                "Entre na sala musical para votar nas músicas da fila.");

        MultiTuneTrackProposal proposal = proposals.findByIdForUpdate(proposalId)
                .orElseThrow(() -> new BusinessException("TRACK_PROPOSAL_NOT_FOUND",
                        "Proposta de música não encontrada."));

        if (!Objects.equals(proposal.getGroup().getId(), activeGroup.getId())) {
            throw new BusinessException("NOT_GROUP_MEMBER",
                    "Somente participantes do grupo podem votar nesta proposta.");
        }
        if (proposal.getStatus() != TrackProposalStatus.PENDING) {
            throw new BusinessException("TRACK_PROPOSAL_ALREADY_RESOLVED",
                    "Esta votação já foi encerrada.");
        }

        Instant now = clock.instant();
        MultiTuneTrackVote existing = votes.findByProposal_IdAndUser_Id(proposal.getId(), currentUser.getId())
                .orElse(null);
        if (existing != null) {
            existing.updateChoice(payload.choice(), now);
            votes.saveAndFlush(existing);
        } else {
            votes.saveAndFlush(new MultiTuneTrackVote(proposal, currentUser, payload.choice(), now));
        }

        List<MultiTuneTrackVote> allVotes = votes.findByProposal_Id(proposal.getId());
        int approveCount = countVotes(allVotes, activeGroup, TrackVoteChoice.APPROVE);
        int rejectCount = countVotes(allVotes, activeGroup, TrackVoteChoice.REJECT);
        int onlineCount = roomService.onlineMemberCount(participantGroup);
        int requiredVotes = requiredVotesFor(onlineCount);

        TrackProposalStatus outcome = resolveOutcome(approveCount, rejectCount, onlineCount);
        Instant resolvedAt = null;

        if (outcome != TrackProposalStatus.PENDING) {
            int updated = proposals.transitionStatus(
                    proposal.getId(), TrackProposalStatus.PENDING, outcome, now);
            if (updated != 1) {
                throw new BusinessException("TRACK_PROPOSAL_ALREADY_RESOLVED",
                        "Esta votação já foi encerrada.");
            }
            resolvedAt = now;
            if (outcome == TrackProposalStatus.APPROVED) {
                TrackCatalog.Track track = new TrackCatalog.Track(
                        proposal.getTrackId(),
                        proposal.getTitle(),
                        proposal.getArtist(),
                        proposal.getImageUrl(),
                        proposal.getDurationMs());
                roomService.enqueueVotedTrack(participantGroup, track, proposal.getProposedBy().getId());
            }
        }

        return new TrackProposalInfo(
                proposal.getId(),
                activeGroup.getId(),
                proposal.getProposedBy().getId(),
                proposal.getProposedBy().getName(),
                proposal.getTrackId(),
                proposal.getTitle(),
                proposal.getArtist(),
                proposal.getImageUrl(),
                proposal.getDurationMs(),
                outcome,
                approveCount,
                rejectCount,
                onlineCount,
                requiredVotes,
                payload.choice(),
                proposal.getCreatedAt(),
                resolvedAt);
    }

    static int requiredVotesFor(int onlineCount) {
        return Math.max(2, (onlineCount / 2) + 1);
    }

    static TrackProposalStatus resolveOutcome(int approveCount, int rejectCount, int onlineCount) {
        int required = requiredVotesFor(onlineCount);
        if (approveCount >= required) {
            return TrackProposalStatus.APPROVED;
        }
        int effectiveVoters = Math.max(onlineCount, approveCount + rejectCount);
        if (effectiveVoters >= 2 && rejectCount > 0 && (effectiveVoters - rejectCount) < required) {
            return TrackProposalStatus.REJECTED;
        }
        return TrackProposalStatus.PENDING;
    }

    private MultiTuneGroup requireActiveGroup(Long userId) {
        MultiTuneGroup group = groups.findCurrentByMemberUserId(userId)
                .orElseThrow(() -> new BusinessException("GROUP_NOT_FOUND",
                        "Você ainda não participa de um grupo MultiTune."));
        if (!group.isActive() || !group.hasValidParticipantCount()) {
            throw new BusinessException("GROUP_MIN_PARTICIPANTS_NOT_MET",
                    "O grupo precisa ter entre " + MultiTuneGroup.MIN_PARTICIPANTS + " e "
                            + MultiTuneGroup.MAX_PARTICIPANTS + " participantes para usar a votação da sala.");
        }
        return group;
    }

    private ParticipantGroup requireParticipantGroup(Long userId, Long expectedGroupId) {
        return participantLinks.findActiveGroupFor(userId)
                .filter(group -> Objects.equals(group.id(), expectedGroupId))
                .orElseThrow(() -> new ApplicationException(ErrorType.CONFLICT,
                        participantLinks.groupChangedMessage()));
    }

    private void requireOnlineInRoom(Long groupId, Long userId, String message) {
        if (!roomService.isOnlineInGroup(groupId, userId)) {
            throw new ApplicationException(ErrorType.CONFLICT, message);
        }
    }

    private User user(String email) {
        return users.findByEmail(email)
                .orElseThrow(() -> new ApplicationException(ErrorType.UNAUTHENTICATED,
                        "Usuário não encontrado. Entre novamente."));
    }

    private int countVotes(List<MultiTuneTrackVote> allVotes, MultiTuneGroup group, TrackVoteChoice choice) {
        return (int) allVotes.stream()
                .filter(vote -> vote.getChoice() == choice)
                .filter(vote -> vote.getUser() != null && group.containsUser(vote.getUser().getId()))
                .count();
    }

    private TrackProposalInfo toInfo(
            MultiTuneTrackProposal proposal,
            List<MultiTuneTrackVote> proposalVotes,
            MultiTuneGroup group,
            Long currentUserId,
            int onlineCount,
            int requiredVotes,
            TrackProposalStatus status,
            Instant resolvedAt) {
        int approveCount = countVotes(proposalVotes, group, TrackVoteChoice.APPROVE);
        int rejectCount = countVotes(proposalVotes, group, TrackVoteChoice.REJECT);
        TrackVoteChoice myVote = proposalVotes.stream()
                .filter(vote -> vote.getUser() != null && Objects.equals(vote.getUser().getId(), currentUserId))
                .map(MultiTuneTrackVote::getChoice)
                .findFirst()
                .orElse(null);

        return new TrackProposalInfo(
                proposal.getId(),
                group.getId(),
                proposal.getProposedBy().getId(),
                proposal.getProposedBy().getName(),
                proposal.getTrackId(),
                proposal.getTitle(),
                proposal.getArtist(),
                proposal.getImageUrl(),
                proposal.getDurationMs(),
                status,
                approveCount,
                rejectCount,
                onlineCount,
                requiredVotes,
                myVote,
                proposal.getCreatedAt(),
                resolvedAt);
    }
}
