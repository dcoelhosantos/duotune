package br.com.duotune.service;

import br.com.duotune.dto.MultiTuneMatchResponse;
import br.com.duotune.dto.RecentPlay;
import br.com.duotune.exception.ApplicationException;
import br.com.duotune.exception.BusinessException;
import br.com.duotune.exception.ErrorType;
import br.com.duotune.model.MultiTuneGroup;
import br.com.duotune.model.MultiTuneGroupMember;
import br.com.duotune.model.MultiTuneMatch;
import br.com.duotune.model.MultiTuneMatchListeningEntry;
import br.com.duotune.model.User;
import br.com.duotune.port.music.ListeningHistory;
import br.com.duotune.repository.MultiTuneGroupRepository;
import br.com.duotune.repository.MultiTuneMatchRepository;
import br.com.duotune.repository.UserRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@ConditionalOnProperty(name = "framework.instance", havingValue = "multitune")
public class MultiTuneMatchService {
    private final UserRepository users;
    private final MultiTuneGroupRepository groups;
    private final MultiTuneMatchRepository matches;
    private final ListeningHistory listeningHistory;
    private final TransactionTemplate transactions;

    public MultiTuneMatchService(
            UserRepository users,
            MultiTuneGroupRepository groups,
            MultiTuneMatchRepository matches,
            ListeningHistory listeningHistory,
            PlatformTransactionManager manager) {
        this.users = users;
        this.groups = groups;
        this.matches = matches;
        this.listeningHistory = listeningHistory;
        transactions = new TransactionTemplate(manager);
    }

    public MultiTuneMatchResponse.Overview overview(String email) {
        return transactions.execute(status -> overview(activeGroupInTransaction(email).group()));
    }

    public MultiTuneMatchResponse.Overview calculate(String email) {
        GroupSnapshot original = transactions.execute(status -> activeGroupInTransaction(email));

        List<List<RecentPlay>> histories = new ArrayList<>();
        for (User member : original.members()) {
            histories.add(listeningHistory.recent(member));
        }
        List<String> withoutHistory = new ArrayList<>();
        for (int index = 0; index < histories.size(); index++) {
            if (histories.get(index).isEmpty()) withoutHistory.add(original.members().get(index).getName());
        }
        if (!withoutHistory.isEmpty()) {
            throw new ApplicationException(ErrorType.UNPROCESSABLE,
                    "Todas as pessoas do grupo precisam ter músicas no histórico recente do Spotify. "
                            + "Peça a " + String.join(", ", withoutHistory)
                            + " para ouvir algumas faixas e tentar novamente.");
        }

        MultiTuneMatchCalculator.Score score = MultiTuneMatchCalculator.calculate(histories);
        return transactions.execute(status -> {
            GroupSnapshot current = activeGroupInTransaction(email);
            if (!Objects.equals(current.group().getId(), original.group().getId())
                    || !current.memberIds().equals(original.memberIds())) {
                throw new ApplicationException(ErrorType.CONFLICT,
                        "O grupo ou seus participantes mudaram durante o cálculo. Atualize e tente novamente.");
            }

            MultiTuneMatch match = new MultiTuneMatch(current.group(), score);
            for (int index = 0; index < histories.size(); index++) {
                User member = current.members().get(index);
                histories.get(index).forEach(play ->
                        match.getEntries().add(new MultiTuneMatchListeningEntry(match, member, play)));
            }
            matches.save(match);
            return overview(current.group());
        });
    }

    private GroupSnapshot activeGroupInTransaction(String email) {
        User currentUser = users.findByEmail(email)
                .orElseThrow(() -> new ApplicationException(ErrorType.UNAUTHENTICATED,
                        "Usuário não encontrado. Entre novamente."));
        MultiTuneGroup group = groups.findCurrentByMemberUserId(currentUser.getId())
                .orElseThrow(() -> new BusinessException("GROUP_NOT_FOUND",
                        "Você ainda não participa de um grupo MultiTune."));
        if (!group.isActive() || !group.hasValidParticipantCount()) {
            throw new BusinessException("GROUP_MIN_PARTICIPANTS_NOT_MET",
                    "O grupo precisa ter entre " + MultiTuneGroup.MIN_PARTICIPANTS + " e "
                            + MultiTuneGroup.MAX_PARTICIPANTS + " participantes para calcular o match.");
        }

        List<User> members = group.getMembers().stream().map(MultiTuneGroupMember::getUser).toList();
        List<Long> memberIds = members.stream().map(User::getId).toList();
        return new GroupSnapshot(group, members, memberIds);
    }

    private MultiTuneMatchResponse.Overview overview(MultiTuneGroup group) {
        List<MultiTuneMatch> history = matches.findTop10ByGroupIdOrderByCalculatedAtDescIdDesc(group.getId());
        return new MultiTuneMatchResponse.Overview(
                history.isEmpty() ? null : response(history.get(0)),
                history.stream()
                        .map(match -> new MultiTuneMatchResponse.History(
                                match.getId(), match.getCalculatedAt(), match.getParticipantCount(),
                                match.getPercentage()))
                        .toList());
    }

    private MultiTuneMatchResponse response(MultiTuneMatch match) {
        Map<Long, User> usersById = new HashMap<>();
        Map<Long, List<RecentPlay>> historiesByUser = new HashMap<>();
        for (MultiTuneMatchListeningEntry entry : match.getEntries()) {
            Long userId = entry.getUser().getId();
            usersById.putIfAbsent(userId, entry.getUser());
            historiesByUser.computeIfAbsent(userId, ignored -> new ArrayList<>()).add(entry.toPlay());
        }

        List<MultiTuneMatchResponse.Member> members = usersById.values().stream()
                .sorted(Comparator.comparing(User::getName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                        .thenComparing(User::getId))
                .map(user -> member(user, historiesByUser.get(user.getId())))
                .toList();

        return new MultiTuneMatchResponse(
                match.getId(),
                match.getCalculatedAt(),
                match.getFormulaVersion(),
                match.getParticipantCount(),
                match.getComparisonCount(),
                match.getPercentage(),
                match.getArtistSimilarity(),
                match.getTrackSimilarity(),
                match.getArtistPoints(),
                match.getTrackBonus(),
                members,
                sharedItems(historiesByUser, match.getParticipantCount(), true),
                sharedItems(historiesByUser, match.getParticipantCount(), false));
    }

    private MultiTuneMatchResponse.Member member(User user, List<RecentPlay> plays) {
        return new MultiTuneMatchResponse.Member(
                user.getId(),
                user.getName(),
                plays.size(),
                MatchCalculator.trackIds(plays).size(),
                MatchCalculator.artistIds(plays).size(),
                plays.stream().map(RecentPlay::playedAt).min(Comparator.naturalOrder()).orElse(null),
                plays.stream().map(RecentPlay::playedAt).max(Comparator.naturalOrder()).orElse(null));
    }

    /** Lista itens ouvidos por uma maioria simples dos participantes, ordenados por alcance. */
    private List<MultiTuneMatchResponse.SharedItem> sharedItems(
            Map<Long, List<RecentPlay>> historiesByUser, int participantCount, boolean artists) {
        int majority = participantCount / 2 + 1;
        Map<String, Set<Long>> listenersByItem = new HashMap<>();
        Map<String, String> namesByItem = new HashMap<>();

        historiesByUser.forEach((userId, plays) -> {
            if (artists) {
                for (RecentPlay play : plays) {
                    play.artists().forEach((id, name) -> {
                        listenersByItem.computeIfAbsent(id, ignored -> new HashSet<>()).add(userId);
                        namesByItem.putIfAbsent(id, name);
                    });
                }
            } else {
                for (RecentPlay play : plays) {
                    listenersByItem.computeIfAbsent(play.trackId(), ignored -> new HashSet<>()).add(userId);
                    namesByItem.putIfAbsent(play.trackId(), play.trackName());
                }
            }
        });

        return listenersByItem.entrySet().stream()
                .filter(entry -> entry.getValue().size() >= majority)
                .map(entry -> new MultiTuneMatchResponse.SharedItem(
                        entry.getKey(), namesByItem.get(entry.getKey()), entry.getValue().size()))
                .sorted(Comparator.comparingInt(MultiTuneMatchResponse.SharedItem::participantCount).reversed()
                        .thenComparing(MultiTuneMatchResponse.SharedItem::name, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(MultiTuneMatchResponse.SharedItem::id))
                .toList();
    }

    private record GroupSnapshot(MultiTuneGroup group, List<User> members, List<Long> memberIds) {}
}
