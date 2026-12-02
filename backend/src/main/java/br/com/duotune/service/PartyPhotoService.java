package br.com.duotune.service;

import br.com.duotune.dto.PartyGuestDtos.SessionInfo;
import br.com.duotune.dto.PartyPhotoDtos.AlbumDetails;
import br.com.duotune.dto.PartyPhotoDtos.AlbumSummary;
import br.com.duotune.dto.PartyPhotoDtos.PhotoInfo;
import br.com.duotune.exception.ApplicationException;
import br.com.duotune.exception.BusinessException;
import br.com.duotune.exception.ErrorType;
import br.com.duotune.framework.model.ExperienceRecordType;
import br.com.duotune.framework.policy.ExperienceRecordingPolicy;
import br.com.duotune.model.PartyPhotoSubmission;
import br.com.duotune.model.PartyRoom;
import br.com.duotune.model.User;
import br.com.duotune.repository.PartyPhotoSubmissionRepository;
import br.com.duotune.repository.PartyRoomRepository;
import br.com.duotune.repository.UserRepository;
import java.io.IOException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@ConditionalOnProperty(name = "framework.instance", havingValue = "partytune")
public class PartyPhotoService {
    private static final ZoneId PARTY_ZONE = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter ALBUM_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final PartyPhotoSubmissionRepository photos;
    private final PartyRoomRepository parties;
    private final UserRepository users;
    private final PartyGuestSessionService guestSessions;
    private final ImageProcessingService imageProcessing;
    private final ExperienceRecordingPolicy recordingPolicy;

    public PartyPhotoService(PartyPhotoSubmissionRepository photos, PartyRoomRepository parties,
            UserRepository users, PartyGuestSessionService guestSessions,
            ImageProcessingService imageProcessing, ExperienceRecordingPolicy recordingPolicy) {
        this.photos = photos;
        this.parties = parties;
        this.users = users;
        this.guestSessions = guestSessions;
        this.imageProcessing = imageProcessing;
        this.recordingPolicy = recordingPolicy;
    }

    @Transactional
    public void submit(String guestToken, MultipartFile image) throws IOException {
        requireAlbumSupport();
        SessionInfo session = guestSessions.current(guestToken);
        PartyRoom party = activeParty(session.partyId());
        String imageData = imageProcessing.createMemoryImage(image);
        photos.save(new PartyPhotoSubmission(party, session.guestId(), session.displayName(), imageData));
    }

    @Transactional(readOnly = true)
    public List<PhotoInfo> listPendingForDj(String djEmail) {
        requireAlbumSupport();
        User dj = user(djEmail);
        PartyRoom party = parties.findByDj_IdAndActiveTrue(dj.getId())
                .orElseThrow(() -> new BusinessException("PARTY_NOT_FOUND", "Você não possui uma festa ativa."));
        return photos.findByPartyRoom_IdAndApprovedFalseOrderBySubmittedAtAsc(party.getId())
                .stream().map(this::photoInfo).toList();
    }

    @Transactional
    public void accept(String djEmail, Long photoId) {
        requireAlbumSupport();
        PartyPhotoSubmission photo = requirePendingPhotoForDj(djEmail, photoId);
        photo.approve();
    }

    @Transactional
    public void reject(String djEmail, Long photoId) {
        requireAlbumSupport();
        PartyPhotoSubmission photo = requirePendingPhotoForDj(djEmail, photoId);
        photos.delete(photo);
    }

    @Transactional(readOnly = true)
    public List<AlbumSummary> listAlbums(String djEmail) {
        requireAlbumSupport();
        User dj = user(djEmail);
        return parties.findByDj_IdAndActiveFalseOrderByClosedAtDesc(dj.getId())
                .stream().map(this::albumSummary).toList();
    }

    @Transactional(readOnly = true)
    public AlbumDetails getAlbum(String djEmail, Long partyId) {
        requireAlbumSupport();
        User dj = user(djEmail);
        PartyRoom party = parties.findById(partyId)
                .filter(item -> !item.isActive() && Objects.equals(item.getDj().getId(), dj.getId()))
                .orElseThrow(() -> new BusinessException("PARTY_ALBUM_NOT_FOUND", "Álbum da festa não encontrado."));
        List<PhotoInfo> approvedPhotos = photos
                .findByPartyRoom_IdAndApprovedTrueOrderBySubmittedAtAsc(party.getId())
                .stream().map(this::photoInfo).toList();
        return new AlbumDetails(albumSummary(party), approvedPhotos);
    }

    @Transactional
    public int archiveOnPartyClose(Long partyId) {
        if (!recordingPolicy.supports(ExperienceRecordType.MEMORY_ALBUM)) return 0;
        photos.deletePendingForParty(partyId);
        return Math.toIntExact(photos.countByPartyRoom_IdAndApprovedTrue(partyId));
    }

    private PartyPhotoSubmission requirePendingPhotoForDj(String djEmail, Long photoId) {
        User dj = user(djEmail);
        PartyPhotoSubmission photo = photos.findByIdForUpdate(photoId)
                .orElseThrow(() -> new BusinessException("PARTY_PHOTO_NOT_FOUND", "Foto não encontrada."));
        PartyRoom party = photo.getPartyRoom();
        if (!Objects.equals(party.getDj().getId(), dj.getId())) {
            throw new BusinessException("UNAUTHORIZED_ACTION", "Somente o DJ desta festa pode moderar as fotos.");
        }
        if (!party.isActive()) {
            throw new BusinessException("PARTY_CLOSED", "Esta festa já foi encerrada.");
        }
        if (photo.isApproved()) {
            throw new BusinessException("PARTY_PHOTO_ALREADY_MODERATED", "Esta foto já foi aprovada.");
        }
        return photo;
    }

    private PartyRoom activeParty(Long partyId) {
        PartyRoom party = parties.findById(partyId).orElse(null);
        if (party == null || !party.isActive()) {
            throw new BusinessException("GUEST_SESSION_EXPIRED", "O DJ encerrou a festa e sua sessão foi finalizada.");
        }
        return party;
    }

    private AlbumSummary albumSummary(PartyRoom party) {
        String date = ALBUM_DATE.format(party.getClosedAt().atZone(PARTY_ZONE));
        return new AlbumSummary(party.getId(), "Álbum da festa · " + date, party.getJoinCode(),
                party.getStartedAt(), party.getClosedAt(),
                photos.countByPartyRoom_IdAndApprovedTrue(party.getId()));
    }

    private PhotoInfo photoInfo(PartyPhotoSubmission photo) {
        return new PhotoInfo(photo.getId(), photo.getGuestName(), photo.getImageData(), photo.getSubmittedAt());
    }

    private User user(String email) {
        return users.findByEmail(email)
                .orElseThrow(() -> new ApplicationException(ErrorType.UNAUTHENTICATED,
                        "Usuário não encontrado. Entre novamente."));
    }

    private void requireAlbumSupport() {
        if (!recordingPolicy.supports(ExperienceRecordType.MEMORY_ALBUM)) {
            throw new BusinessException("FEATURE_NOT_SUPPORTED", "Esta instância não possui álbuns de fotos de festa.");
        }
    }
}
