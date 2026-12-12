package br.com.duotune.service;

import br.com.duotune.dto.MultiTuneVotingDtos.CastTrackVoteRequest;
import br.com.duotune.dto.MultiTuneVotingDtos.CreateTrackProposalRequest;
import br.com.duotune.dto.MultiTuneVotingDtos.TrackProposalInfo;
import br.com.duotune.dto.RoomDtos.AddTrackRequest;
import br.com.duotune.dto.RoomDtos.State;
import br.com.duotune.exception.ApplicationException;
import br.com.duotune.exception.BusinessException;
import br.com.duotune.exception.ErrorType;
import br.com.duotune.framework.model.GroupParticipant;
import br.com.duotune.framework.model.ParticipantGroup;
import br.com.duotune.framework.model.ParticipantRole;
import br.com.duotune.framework.policy.ParticipantLinkPolicy;
import br.com.duotune.instance.multitune.MultiTuneMusicRoomPolicy;
import br.com.duotune.integration.room.RoomPublisher;
import br.com.duotune.model.MultiTuneGroup;
import br.com.duotune.model.MultiTuneTrackProposal;
import br.com.duotune.model.MultiTuneTrackVote;
import br.com.duotune.model.User;
import br.com.duotune.model.enums.TrackProposalStatus;
import br.com.duotune.model.enums.TrackVoteChoice;
import br.com.duotune.port.music.TrackCatalog;
import br.com.duotune.port.room.RoomSessionAccess;
import br.com.duotune.repository.MultiTuneGroupRepository;
import br.com.duotune.repository.MultiTuneTrackProposalRepository;
import br.com.duotune.repository.MultiTuneTrackVoteRepository;
import br.com.duotune.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class MultiTuneQueueVotingServiceTest {
    private static final String TRACK_ID = "4cOdK2wGLETKBW3PvgPWqT";
    private static final Instant NOW = Instant.parse("2026-12-12T04:00:00Z");

    private MultiTuneTrackProposalRepository proposals;
    private MultiTuneTrackVoteRepository votes;
    private MultiTuneGroupRepository groups;
    private UserRepository users;
    private ParticipantLinkPolicy participantLinks;
    private TrackCatalog trackCatalog;
    private RoomService roomService;
    private MultiTuneQueueVotingService service;

    private User ana;
    private User bia;
    private User caio;
    private User davi;
    private MultiTuneGroup group;
    private ParticipantGroup participantGroup;

    @BeforeEach
    void setUp() {
        proposals = mock(MultiTuneTrackProposalRepository.class);
        votes = mock(MultiTuneTrackVoteRepository.class);
        groups = mock(MultiTuneGroupRepository.class);
        users = mock(UserRepository.class);
        participantLinks = mock(ParticipantLinkPolicy.class);
        trackCatalog = mock(TrackCatalog.class);
        roomService = mock(RoomService.class);

        service = new MultiTuneQueueVotingService(
                proposals, votes, groups, users, participantLinks, trackCatalog, roomService,
                Clock.fixed(NOW, ZoneOffset.UTC));

        ana = user(1L, "ana@mail.com", "Ana");
        bia = user(2L, "bia@mail.com", "Bia");
        caio = user(3L, "caio@mail.com", "Caio");
        davi = user(4L, "davi@mail.com", "Davi");

        group = new MultiTuneGroup();
        group.setId(40L);
        group.addMember(ana, NOW);
        group.addMember(bia, NOW.plusSeconds(1));
        group.addMember(caio, NOW.plusSeconds(2));
        group.addMember(davi, NOW.plusSeconds(3));

        participantGroup = new ParticipantGroup(40L, List.of(
                participant(ana), participant(bia), participant(caio), participant(davi)));

        for (User member : List.of(ana, bia, caio, davi)) {
            when(users.findByEmail(member.getEmail())).thenReturn(Optional.of(member));
            when(groups.findCurrentByMemberUserId(member.getId())).thenReturn(Optional.of(group));
            when(participantLinks.findActiveGroupFor(member.getId())).thenReturn(Optional.of(participantGroup));
            when(roomService.isOnlineInGroup(40L, member.getId())).thenReturn(true);
        }
        when(groups.findByIdForUpdate(40L)).thenReturn(Optional.of(group));
        when(trackCatalog.track(any(), eq(TRACK_ID))).thenReturn(
                new TrackCatalog.Track(TRACK_ID, "Never Gonna Give You Up", "Rick Astley", "https://img", 213000L));
    }

    @Test
    void proposeCreatesPendingProposalWithCanonicalMetadataAndInitialAuthorVote() {
        when(proposals.existsByGroup_IdAndTrackIdAndStatus(40L, TRACK_ID, TrackProposalStatus.PENDING))
                .thenReturn(false);
        when(proposals.save(any(MultiTuneTrackProposal.class))).thenAnswer(invocation -> {
            MultiTuneTrackProposal saved = invocation.getArgument(0);
            saved.setId(100L);
            return saved;
        });
        when(votes.saveAndFlush(any(MultiTuneTrackVote.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(roomService.onlineMemberCount(participantGroup)).thenReturn(3);

        TrackProposalInfo result = service.propose(ana.getEmail(), new CreateTrackProposalRequest(TRACK_ID));

        assertEquals(100L, result.id());
        assertEquals(TrackProposalStatus.PENDING, result.status());
        assertEquals("Never Gonna Give You Up", result.title());
        assertEquals("Rick Astley", result.artist());
        assertEquals(1, result.approveCount());
        assertEquals(0, result.rejectCount());
        assertEquals(3, result.onlineCount());
        assertEquals(2, result.requiredVotes());
        assertEquals(TrackVoteChoice.APPROVE, result.myVote());
        verify(roomService, never()).enqueueVotedTrack(any(), any(), any());
    }

    @Test
    void proposeRejectsOfflineUserAndDuplicatePendingTrack() {
        when(roomService.isOnlineInGroup(40L, ana.getId())).thenReturn(false);
        ApplicationException offline = assertThrows(ApplicationException.class,
                () -> service.propose(ana.getEmail(), new CreateTrackProposalRequest(TRACK_ID)));
        assertEquals(ErrorType.CONFLICT, offline.getType());

        when(roomService.isOnlineInGroup(40L, ana.getId())).thenReturn(true);
        when(proposals.existsByGroup_IdAndTrackIdAndStatus(40L, TRACK_ID, TrackProposalStatus.PENDING))
                .thenReturn(true);
        BusinessException duplicate = assertThrows(BusinessException.class,
                () -> service.propose(ana.getEmail(), new CreateTrackProposalRequest(TRACK_ID)));
        assertEquals("TRACK_PROPOSAL_ALREADY_PENDING", duplicate.getCode());
    }

    @Test
    void votingApprovesAndEnqueuesWhenSimpleMajorityOfOnlineMembersIsReached() {
        MultiTuneTrackProposal proposal = proposal(101L, group, ana);
        List<MultiTuneTrackVote> storedVotes = new ArrayList<>();
        storedVotes.add(new MultiTuneTrackVote(proposal, ana, TrackVoteChoice.APPROVE, NOW));

        when(proposals.findByIdForUpdate(101L)).thenReturn(Optional.of(proposal));
        when(votes.findByProposal_IdAndUser_Id(101L, bia.getId())).thenReturn(Optional.empty());
        when(votes.findByProposal_IdAndUser_Id(101L, caio.getId())).thenReturn(Optional.empty());
        when(votes.saveAndFlush(any(MultiTuneTrackVote.class))).thenAnswer(invocation -> {
            MultiTuneTrackVote vote = invocation.getArgument(0);
            storedVotes.removeIf(v -> v.getUser().getId().equals(vote.getUser().getId()));
            storedVotes.add(vote);
            return vote;
        });
        when(votes.findByProposal_Id(101L)).thenAnswer(invocation -> List.copyOf(storedVotes));
        when(roomService.onlineMemberCount(participantGroup)).thenReturn(4);
        when(proposals.transitionStatus(101L, TrackProposalStatus.PENDING, TrackProposalStatus.APPROVED, NOW))
                .thenReturn(1);

        // 4 online -> exige 3 votos: voto da Bia deixa 2/3 (PENDING)
        TrackProposalInfo secondVote = service.vote(bia.getEmail(), 101L, new CastTrackVoteRequest(TrackVoteChoice.APPROVE));
        assertEquals(TrackProposalStatus.PENDING, secondVote.status());
        assertEquals(2, secondVote.approveCount());
        assertEquals(3, secondVote.requiredVotes());
        verify(roomService, never()).enqueueVotedTrack(any(), any(), any());

        // Voto do Caio fecha 3/3 -> APPROVED e entra na fila
        TrackProposalInfo thirdVote = service.vote(caio.getEmail(), 101L, new CastTrackVoteRequest(TrackVoteChoice.APPROVE));
        assertEquals(TrackProposalStatus.APPROVED, thirdVote.status());
        assertEquals(3, thirdVote.approveCount());
        verify(roomService).enqueueVotedTrack(
                eq(participantGroup),
                eq(new TrackCatalog.Track(TRACK_ID, "Never Gonna Give You Up", "Rick Astley", "https://img", 213000L)),
                eq(ana.getId()));
    }

    @Test
    void votingAutomaticallyRejectsWhenMajorityBecomesImpossible() {
        MultiTuneTrackProposal proposal = proposal(102L, group, ana);
        List<MultiTuneTrackVote> storedVotes = new ArrayList<>();
        storedVotes.add(new MultiTuneTrackVote(proposal, ana, TrackVoteChoice.APPROVE, NOW));

        when(proposals.findByIdForUpdate(102L)).thenReturn(Optional.of(proposal));
        when(votes.findByProposal_IdAndUser_Id(eq(102L), any())).thenReturn(Optional.empty());
        when(votes.saveAndFlush(any(MultiTuneTrackVote.class))).thenAnswer(invocation -> {
            MultiTuneTrackVote vote = invocation.getArgument(0);
            storedVotes.add(vote);
            return vote;
        });
        when(votes.findByProposal_Id(102L)).thenAnswer(invocation -> List.copyOf(storedVotes));
        when(roomService.onlineMemberCount(participantGroup)).thenReturn(4);
        when(proposals.transitionStatus(102L, TrackProposalStatus.PENDING, TrackProposalStatus.REJECTED, NOW))
                .thenReturn(1);

        // 4 online (exige 3): 1 REJECT ainda permite chegar a 3 -> PENDING
        TrackProposalInfo firstReject = service.vote(bia.getEmail(), 102L, new CastTrackVoteRequest(TrackVoteChoice.REJECT));
        assertEquals(TrackProposalStatus.PENDING, firstReject.status());

        // 2º REJECT deixa no máximo 2 possíveis (< 3) -> REJECTED automaticamente
        TrackProposalInfo secondReject = service.vote(caio.getEmail(), 102L, new CastTrackVoteRequest(TrackVoteChoice.REJECT));
        assertEquals(TrackProposalStatus.REJECTED, secondReject.status());
        assertEquals(2, secondReject.rejectCount());
        verify(roomService, never()).enqueueVotedTrack(any(), any(), any());
    }

    @Test
    void memberCanChangeVoteBeforeResolution() {
        MultiTuneTrackProposal proposal = proposal(103L, group, ana);
        MultiTuneTrackVote biaVote = new MultiTuneTrackVote(proposal, bia, TrackVoteChoice.REJECT, NOW);
        List<MultiTuneTrackVote> storedVotes = List.of(
                new MultiTuneTrackVote(proposal, ana, TrackVoteChoice.APPROVE, NOW),
                biaVote);

        when(proposals.findByIdForUpdate(103L)).thenReturn(Optional.of(proposal));
        when(votes.findByProposal_IdAndUser_Id(103L, bia.getId())).thenReturn(Optional.of(biaVote));
        when(votes.saveAndFlush(biaVote)).thenReturn(biaVote);
        when(votes.findByProposal_Id(103L)).thenReturn(storedVotes);
        when(roomService.onlineMemberCount(participantGroup)).thenReturn(3);
        when(proposals.transitionStatus(103L, TrackProposalStatus.PENDING, TrackProposalStatus.APPROVED, NOW))
                .thenReturn(1);

        TrackProposalInfo updated = service.vote(bia.getEmail(), 103L, new CastTrackVoteRequest(TrackVoteChoice.APPROVE));

        assertEquals(TrackProposalStatus.APPROVED, updated.status());
        assertEquals(2, updated.approveCount());
        assertEquals(0, updated.rejectCount());
        assertEquals(TrackVoteChoice.APPROVE, updated.myVote());
        verify(roomService).enqueueVotedTrack(eq(participantGroup), any(), eq(ana.getId()));
    }

    @Test
    void rejectsVotingFromOtherGroupOrConcurrentAlreadyResolvedProposal() {
        MultiTuneGroup otherGroup = new MultiTuneGroup();
        otherGroup.setId(99L);
        MultiTuneTrackProposal foreignProposal = proposal(104L, otherGroup, ana);
        when(proposals.findByIdForUpdate(104L)).thenReturn(Optional.of(foreignProposal));

        BusinessException foreignError = assertThrows(BusinessException.class,
                () -> service.vote(bia.getEmail(), 104L, new CastTrackVoteRequest(TrackVoteChoice.APPROVE)));
        assertEquals("NOT_GROUP_MEMBER", foreignError.getCode());

        // Transição concorrente (0 linhas atualizadas) não enfileira duplicado
        MultiTuneTrackProposal raced = proposal(105L, group, ana);
        List<MultiTuneTrackVote> storedVotes = List.of(
                new MultiTuneTrackVote(raced, ana, TrackVoteChoice.APPROVE, NOW),
                new MultiTuneTrackVote(raced, bia, TrackVoteChoice.APPROVE, NOW));
        when(proposals.findByIdForUpdate(105L)).thenReturn(Optional.of(raced));
        when(votes.findByProposal_IdAndUser_Id(105L, bia.getId())).thenReturn(Optional.empty());
        when(votes.saveAndFlush(any(MultiTuneTrackVote.class))).thenAnswer(i -> i.getArgument(0));
        when(votes.findByProposal_Id(105L)).thenReturn(storedVotes);
        when(roomService.onlineMemberCount(participantGroup)).thenReturn(2);
        when(proposals.transitionStatus(105L, TrackProposalStatus.PENDING, TrackProposalStatus.APPROVED, NOW))
                .thenReturn(0);

        BusinessException racedError = assertThrows(BusinessException.class,
                () -> service.vote(bia.getEmail(), 105L, new CastTrackVoteRequest(TrackVoteChoice.APPROVE)));
        assertEquals("TRACK_PROPOSAL_ALREADY_RESOLVED", racedError.getCode());
        verify(roomService, never()).enqueueVotedTrack(any(), any(), any());
    }

    @Test
    void requiredVotesEnforcesMinimumOfTwoAndSimpleMajority() {
        assertEquals(2, MultiTuneQueueVotingService.requiredVotesFor(0));
        assertEquals(2, MultiTuneQueueVotingService.requiredVotesFor(1));
        assertEquals(2, MultiTuneQueueVotingService.requiredVotesFor(2));
        assertEquals(2, MultiTuneQueueVotingService.requiredVotesFor(3));
        assertEquals(3, MultiTuneQueueVotingService.requiredVotesFor(4));
        assertEquals(3, MultiTuneQueueVotingService.requiredVotesFor(5));
        assertEquals(4, MultiTuneQueueVotingService.requiredVotesFor(6));
        assertEquals(6, MultiTuneQueueVotingService.requiredVotesFor(10));
        assertEquals(TrackProposalStatus.PENDING, MultiTuneQueueVotingService.resolveOutcome(1, 0, 1));
    }

    @Test
    void roomServiceBlocksDirectQueueAddInMultiTuneButAllowsEnqueueVotedTrack() {
        RoomPublisher publisher = mock(RoomPublisher.class);
        RoomSessionAccess access = mock(RoomSessionAccess.class);
        RoomPlaylistService roomPlaylists = mock(RoomPlaylistService.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<br.com.duotune.port.room.RoomStatePersistence> persistence = mock(ObjectProvider.class);
        when(persistence.getIfAvailable()).thenReturn(null);
        when(publisher.isRoomDestination(40L, "/topic/duos/40/room")).thenReturn(true);
        when(access.isSessionActive("sess-1")).thenReturn(true);

        RoomStore store = new RoomStore(persistence);
        RoomService realRoomService = new RoomService(
                users, participantLinks, new MultiTuneMusicRoomPolicy(), publisher, access,
                trackCatalog, roomPlaylists, store);

        realRoomService.subscribe(ana.getEmail(), "/topic/duos/40/room", "sess-1", "sub-1");
        assertTrue(realRoomService.isOnlineInGroup(40L, ana.getId()));
        assertEquals(1, realRoomService.onlineMemberCount(participantGroup));

        // Adição direta à fila segue bloqueada pela política MultiTune
        ApplicationException denied = assertThrows(ApplicationException.class,
                () -> realRoomService.addTrack(ana.getEmail(), new AddTrackRequest(TRACK_ID)));
        assertEquals(ErrorType.FORBIDDEN, denied.getType());

        // Caminho dedicado de votação insere na fila e publica o estado
        TrackCatalog.Track track = new TrackCatalog.Track(TRACK_ID, "Never Gonna Give You Up", "Rick Astley", "https://img", 213000L);
        State updated = realRoomService.enqueueVotedTrack(participantGroup, track, ana.getId());
        assertEquals(1, updated.queue().size());
        assertEquals(TRACK_ID, updated.queue().get(0).track().id());
        assertEquals(ana.getId(), updated.queue().get(0).addedBy());
    }

    private static User user(Long id, String email, String name) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setName(name);
        return user;
    }

    private static GroupParticipant participant(User user) {
        return new GroupParticipant(user.getId(), user.getName(), null, ParticipantRole.MEMBER);
    }

    private static MultiTuneTrackProposal proposal(Long id, MultiTuneGroup group, User author) {
        MultiTuneTrackProposal proposal = new MultiTuneTrackProposal(
                group, author, TRACK_ID, "Never Gonna Give You Up", "Rick Astley", "https://img", 213000L, NOW);
        proposal.setId(id);
        return proposal;
    }
}
