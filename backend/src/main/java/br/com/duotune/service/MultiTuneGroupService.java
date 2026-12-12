package br.com.duotune.service;

import br.com.duotune.dto.MultiTuneGroupDtos.CreateGroupRequest;
import br.com.duotune.dto.MultiTuneGroupDtos.GroupInfo;
import br.com.duotune.dto.MultiTuneGroupDtos.GroupMemberInfo;
import br.com.duotune.dto.MultiTuneGroupDtos.InviteCodeResponse;
import br.com.duotune.dto.MultiTuneGroupDtos.JoinGroupRequest;
import br.com.duotune.exception.ApplicationException;
import br.com.duotune.exception.BusinessException;
import br.com.duotune.exception.ErrorType;
import br.com.duotune.model.MultiTuneGroup;
import br.com.duotune.model.MultiTuneGroupMember;
import br.com.duotune.model.User;
import br.com.duotune.model.enums.MultiTuneGroupStatus;
import br.com.duotune.repository.MultiTuneGroupMemberRepository;
import br.com.duotune.repository.MultiTuneGroupRepository;
import br.com.duotune.repository.UserRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(name = "framework.instance", havingValue = "multitune")
public class MultiTuneGroupService {
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final List<MultiTuneGroupStatus> OPEN_STATUSES = List.of(
            MultiTuneGroupStatus.FORMING, MultiTuneGroupStatus.ACTIVE);

    private final UserRepository users;
    private final MultiTuneGroupRepository groups;
    private final MultiTuneGroupMemberRepository members;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    @Autowired
    public MultiTuneGroupService(
            UserRepository users,
            MultiTuneGroupRepository groups,
            MultiTuneGroupMemberRepository members,
            ApplicationEventPublisher events) {
        this(users, groups, members, Clock.systemUTC(), events);
    }

    public MultiTuneGroupService(
            UserRepository users,
            MultiTuneGroupRepository groups,
            MultiTuneGroupMemberRepository members,
            Clock clock) {
        this(users, groups, members, clock, null);
    }

    public MultiTuneGroupService(
            UserRepository users,
            MultiTuneGroupRepository groups,
            MultiTuneGroupMemberRepository members,
            Clock clock,
            ApplicationEventPublisher events) {
        this.users = users;
        this.groups = groups;
        this.members = members;
        this.clock = clock;
        this.events = events;
    }

    @Transactional
    public GroupInfo create(String email, CreateGroupRequest request) {
        String name = validateGroupName(request == null ? null : request.name());
        User creator = user(email);
        users.lockParticipants(List.of(creator.getId()));

        if (members.existsByUser_IdAndGroup_StatusIn(creator.getId(), OPEN_STATUSES)) {
            throw new BusinessException("ALREADY_IN_GROUP",
                    "Você já participa de um grupo MultiTune. Saia do grupo atual antes de criar outro.");
        }

        Instant now = clock.instant();
        MultiTuneGroup group = new MultiTuneGroup();
        group.setName(name);
        group.setCreatedBy(creator);
        group.setCreatedAt(now);
        group.rotateInviteCode(generateUniqueCode(), now);
        group.addMember(creator, now);

        MultiTuneGroup saved = groups.save(group);
        return toGroupInfo(saved, now);
    }

    @Transactional(readOnly = true)
    public GroupInfo current(String email) {
        User currentUser = user(email);
        MultiTuneGroup group = groups.findCurrentByMemberUserId(currentUser.getId())
                .orElseThrow(() -> new BusinessException("GROUP_NOT_FOUND",
                        "Você ainda não participa de um grupo MultiTune."));
        return toGroupInfo(group, clock.instant());
    }

    @Transactional
    public GroupInfo join(String email, JoinGroupRequest request) {
        String rawCode = request == null || request.inviteCode() == null ? "" : request.inviteCode().trim();
        if (rawCode.isEmpty()) {
            throw new BusinessException("INVALID_DATA", "Informe o código de convite do grupo.");
        }
        String normalizedCode = rawCode.toUpperCase(Locale.ROOT);

        User joiningUser = user(email);
        users.lockParticipants(List.of(joiningUser.getId()));

        Long groupId = groups.findIdByInviteCodeIgnoreCase(normalizedCode)
                .orElseThrow(() -> new BusinessException("GROUP_INVITE_NOT_FOUND",
                        "Não encontramos um grupo com este código de convite."));

        MultiTuneGroup group = groups.findByIdForUpdate(groupId)
                .orElseThrow(() -> new BusinessException("GROUP_INVITE_NOT_FOUND",
                        "Não encontramos um grupo com este código de convite."));

        if (group.containsUser(joiningUser.getId())) {
            throw new BusinessException("ALREADY_IN_GROUP", "Você já participa deste grupo.");
        }
        if (members.existsByUser_IdAndGroup_StatusIn(joiningUser.getId(), OPEN_STATUSES)) {
            throw new BusinessException("ALREADY_IN_GROUP",
                    "Você já participa de outro grupo MultiTune. Saia do grupo atual antes de entrar em outro.");
        }
        if (group.isClosed()) {
            throw new BusinessException("GROUP_CLOSED", "Este grupo já foi encerrado.");
        }

        Instant now = clock.instant();
        if (group.isInviteCodeExpired(now)) {
            throw new BusinessException("GROUP_INVITE_EXPIRED",
                    "Este código de convite expirou. Peça a um participante para gerar um novo código.");
        }
        if (group.isFull()) {
            throw new BusinessException("GROUP_FULL",
                    "Este grupo já atingiu o limite máximo de " + MultiTuneGroup.MAX_PARTICIPANTS + " participantes.");
        }

        group.addMember(joiningUser, now);
        MultiTuneGroup saved = groups.save(group);
        boolean active = saved.isActive() && saved.hasValidParticipantCount();
        if (active) {
            notifyParticipantsChanged(saved.getId(), null, true);
        }
        return toGroupInfo(saved, now);
    }

    @Transactional
    public InviteCodeResponse regenerateInviteCode(String email) {
        User currentUser = user(email);
        List<Long> openGroupIds = groups.findGroupIdsByMemberUserIdAndStatusIn(currentUser.getId(), OPEN_STATUSES);
        if (openGroupIds.isEmpty()) {
            throw new BusinessException("GROUP_NOT_FOUND", "Você ainda não participa de um grupo MultiTune.");
        }

        MultiTuneGroup group = groups.findByIdForUpdate(openGroupIds.get(0))
                .orElseThrow(() -> new BusinessException("GROUP_NOT_FOUND",
                        "Você ainda não participa de um grupo MultiTune."));

        if (!group.containsUser(currentUser.getId()) || group.isClosed()) {
            throw new BusinessException("GROUP_NOT_FOUND", "Você ainda não participa de um grupo MultiTune.");
        }
        if (group.isFull()) {
            throw new BusinessException("GROUP_FULL",
                    "Este grupo já atingiu o limite máximo de " + MultiTuneGroup.MAX_PARTICIPANTS + " participantes.");
        }

        Instant now = clock.instant();
        group.rotateInviteCode(generateUniqueCode(), now);
        MultiTuneGroup saved = groups.save(group);
        return new InviteCodeResponse(saved.getId(), saved.getInviteCode(), saved.getInviteExpiresAt());
    }

    @Transactional
    public void leave(String email) {
        User currentUser = user(email);
        users.lockParticipants(List.of(currentUser.getId()));

        List<Long> openGroupIds = groups.findGroupIdsByMemberUserIdAndStatusIn(currentUser.getId(), OPEN_STATUSES);
        if (openGroupIds.isEmpty()) {
            throw new BusinessException("GROUP_NOT_FOUND", "Você ainda não participa de um grupo MultiTune.");
        }

        MultiTuneGroup group = groups.findByIdForUpdate(openGroupIds.get(0))
                .orElseThrow(() -> new BusinessException("GROUP_NOT_FOUND",
                        "Você ainda não participa de um grupo MultiTune."));

        Instant now = clock.instant();
        if (!group.removeMember(currentUser.getId(), now)) {
            throw new BusinessException("GROUP_NOT_FOUND", "Você ainda não participa de um grupo MultiTune.");
        }
        groups.save(group);
        notifyParticipantsChanged(group.getId(), currentUser.getId(),
                group.isActive() && group.hasValidParticipantCount());
    }

    private void notifyParticipantsChanged(Long groupId, Long removedUserId, boolean active) {
        if (events != null && groupId != null) {
            events.publishEvent(new MultiTuneGroupParticipantsChangedEvent(groupId, removedUserId, active));
        }
    }

    @Transactional(readOnly = true)
    public List<GroupMemberInfo> participants(String email, Long groupId) {
        User currentUser = user(email);
        MultiTuneGroup group = groups.findDetailedById(groupId)
                .orElseThrow(() -> new BusinessException("GROUP_NOT_FOUND", "Grupo não encontrado."));

        if (!group.containsUser(currentUser.getId())) {
            throw new BusinessException("NOT_GROUP_MEMBER",
                    "Somente participantes do grupo podem consultar seus membros.");
        }
        return toMemberInfos(group);
    }

    @Transactional(readOnly = true)
    public Optional<MultiTuneGroup> findActiveGroupFor(Long userId) {
        return groups.findActiveByMemberUserId(userId);
    }

    @Transactional(readOnly = true)
    public MultiTuneGroup requireActiveGroupFor(Long userId) {
        MultiTuneGroup group = groups.findCurrentByMemberUserId(userId)
                .orElseThrow(() -> new BusinessException("GROUP_NOT_FOUND",
                        "Você ainda não participa de um grupo MultiTune."));
        if (!group.isActive() || !group.hasValidParticipantCount()) {
            throw new BusinessException("GROUP_MIN_PARTICIPANTS_NOT_MET",
                    "O grupo precisa ter entre " + MultiTuneGroup.MIN_PARTICIPANTS + " e "
                            + MultiTuneGroup.MAX_PARTICIPANTS + " participantes para ficar ativo.");
        }
        return group;
    }

    private String validateGroupName(String rawName) {
        String trimmed = rawName == null ? "" : rawName.trim();
        if (trimmed.length() < 2 || trimmed.length() > 100) {
            throw new BusinessException("INVALID_DATA", "O nome do grupo deve ter entre 2 e 100 caracteres.");
        }
        return trimmed;
    }

    private User user(String email) {
        return users.findByEmail(email)
                .orElseThrow(() -> new ApplicationException(ErrorType.UNAUTHENTICATED,
                        "Usuário não encontrado. Entre novamente."));
    }

    private String generateUniqueCode() {
        String code;
        do {
            StringBuilder value = new StringBuilder("MLT-");
            for (int index = 0; index < 5; index++) {
                value.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
            }
            code = value.toString();
        } while (groups.existsByInviteCode(code));
        return code;
    }

    private GroupInfo toGroupInfo(MultiTuneGroup group, Instant now) {
        List<GroupMemberInfo> participantInfos = toMemberInfos(group);
        return new GroupInfo(
                group.getId(),
                group.getName(),
                group.getStatus(),
                group.isActive() && group.hasValidParticipantCount(),
                MultiTuneGroup.MIN_PARTICIPANTS,
                MultiTuneGroup.MAX_PARTICIPANTS,
                participantInfos.size(),
                group.getInviteCode(),
                group.getInviteExpiresAt(),
                group.isInviteCodeExpired(now),
                group.getCreatedAt(),
                group.getActivatedAt(),
                group.getClosedAt(),
                group.getCreatedBy() == null ? null : group.getCreatedBy().getId(),
                participantInfos);
    }

    private List<GroupMemberInfo> toMemberInfos(MultiTuneGroup group) {
        Long creatorId = group.getCreatedBy() == null ? null : group.getCreatedBy().getId();
        return group.getMembers().stream()
                .map(member -> toMemberInfo(member, creatorId))
                .toList();
    }

    private GroupMemberInfo toMemberInfo(MultiTuneGroupMember member, Long creatorId) {
        User participant = member.getUser();
        return new GroupMemberInfo(
                participant.getId(),
                participant.getName(),
                participant.getProfileImageUrl(),
                member.getJoinedAt(),
                Objects.equals(participant.getId(), creatorId));
    }
}
