package br.com.duotune.service;

import br.com.duotune.dto.RecentPlay;
import br.com.duotune.exception.ApplicationException;
import br.com.duotune.exception.BusinessException;
import br.com.duotune.exception.ErrorType;
import br.com.duotune.model.MultiTuneGroup;
import br.com.duotune.model.MultiTuneMatch;
import br.com.duotune.model.User;
import br.com.duotune.port.music.ListeningHistory;
import br.com.duotune.repository.MultiTuneGroupRepository;
import br.com.duotune.repository.MultiTuneMatchRepository;
import br.com.duotune.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MultiTuneMatchServiceTest {
    private static final String EMAIL = "alice@example.com";
    private static final Instant PLAYED_AT = Instant.parse("2026-01-01T00:00:00Z");

    private final UserRepository users = mock(UserRepository.class);
    private final MultiTuneGroupRepository groups = mock(MultiTuneGroupRepository.class);
    private final MultiTuneMatchRepository matches = mock(MultiTuneMatchRepository.class);
    private final ListeningHistory listeningHistory = mock(ListeningHistory.class);
    private MultiTuneMatchService service;
    private User alice;
    private User bob;
    private User carol;

    @BeforeEach void setUp() {
        var manager = mock(PlatformTransactionManager.class);
        when(manager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
        service = new MultiTuneMatchService(users, groups, matches, listeningHistory, manager);

        alice = user(1L, "alice@example.com", "Alice");
        bob = user(2L, "bob@example.com", "Bob");
        carol = user(3L, "carol@example.com", "Carol");
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(alice));
    }

    @Test void missingGroupIsRejectedBeforeReadingHistories() {
        when(groups.findCurrentByMemberUserId(alice.getId())).thenReturn(Optional.empty());

        BusinessException error = assertThrows(BusinessException.class, () -> service.calculate(EMAIL));

        assertEquals("GROUP_NOT_FOUND", error.getCode());
        verify(listeningHistory, never()).recent(any());
        verify(matches, never()).save(any());
    }

    @Test void formingGroupBelowMinimumCannotCalculateMatch() {
        MultiTuneGroup group = group(10L, alice, bob);
        when(groups.findCurrentByMemberUserId(alice.getId())).thenReturn(Optional.of(group));

        BusinessException error = assertThrows(BusinessException.class, () -> service.calculate(EMAIL));

        assertEquals("GROUP_MIN_PARTICIPANTS_NOT_MET", error.getCode());
        verify(listeningHistory, never()).recent(any());
        verify(matches, never()).save(any());
    }

    @Test void memberWithoutHistoryProducesUnprocessableAndDoesNotSave() {
        MultiTuneGroup group = group(10L, alice, bob, carol);
        when(groups.findCurrentByMemberUserId(alice.getId())).thenReturn(Optional.of(group));
        when(listeningHistory.recent(alice)).thenReturn(List.of(play("a", "artist-a")));
        when(listeningHistory.recent(bob)).thenReturn(List.of());
        when(listeningHistory.recent(carol)).thenReturn(List.of(play("c", "artist-c")));

        ApplicationException error = assertThrows(ApplicationException.class, () -> service.calculate(EMAIL));

        assertEquals(ErrorType.UNPROCESSABLE, error.getType());
        verify(matches, never()).save(any());
    }

    @Test void changedParticipantsDuringSpotifyFetchProduceConflict() {
        User replacement = user(4L, "dave@example.com", "Dave");
        MultiTuneGroup before = group(10L, alice, bob, carol);
        MultiTuneGroup after = group(10L, alice, bob, replacement);
        when(groups.findCurrentByMemberUserId(alice.getId()))
                .thenReturn(Optional.of(before), Optional.of(after));
        when(listeningHistory.recent(any())).thenReturn(List.of(play("shared", "artist")));

        ApplicationException error = assertThrows(ApplicationException.class, () -> service.calculate(EMAIL));

        assertEquals(ErrorType.CONFLICT, error.getType());
        verify(matches, never()).save(any());
    }

    @Test void sharedItemsRequireASimpleMajorityOfParticipants() {
        MultiTuneGroup group = group(10L, alice, bob, carol);
        when(groups.findCurrentByMemberUserId(alice.getId())).thenReturn(Optional.of(group));
        when(listeningHistory.recent(alice)).thenReturn(List.of(
                play("shared-track", "artist-majority"), play("alice-track", "artist-alice")));
        when(listeningHistory.recent(bob)).thenReturn(List.of(
                play("shared-track", "artist-majority"), play("bob-track", "artist-bob")));
        when(listeningHistory.recent(carol)).thenReturn(List.of(play("carol-track", "artist-carol")));
        when(matches.save(any())).thenAnswer(invocation -> {
            MultiTuneMatch saved = invocation.getArgument(0, MultiTuneMatch.class);
            when(matches.findTop10ByGroupIdOrderByCalculatedAtDescIdDesc(10L)).thenReturn(List.of(saved));
            return saved;
        });

        var result = service.calculate(EMAIL).latest();

        assertEquals(3, result.comparisonCount());
        assertEquals(1, result.sharedTracks().size());
        assertEquals("shared-track", result.sharedTracks().get(0).id());
        assertEquals(2, result.sharedTracks().get(0).participantCount());
        assertEquals(1, result.sharedArtists().size());
        assertEquals("artist-majority", result.sharedArtists().get(0).id());
        assertEquals(2, result.sharedArtists().get(0).participantCount());
    }

    private MultiTuneGroup group(Long id, User... members) {
        MultiTuneGroup group = new MultiTuneGroup();
        group.setId(id);
        group.setName("Grupo de teste");
        for (int index = 0; index < members.length; index++) {
            group.addMember(members[index], PLAYED_AT.plusSeconds(index));
        }
        return group;
    }

    private User user(Long id, String email, String name) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setName(name);
        return user;
    }

    private RecentPlay play(String trackId, String artistId) {
        return new RecentPlay(trackId, trackId, PLAYED_AT, Map.of(artistId, artistId));
    }
}
