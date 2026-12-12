package br.com.duotune.service;

import br.com.duotune.dto.MultiTuneMemoryDtos.AlbumInfo;
import br.com.duotune.dto.MultiTuneMemoryDtos.CreateAlbumRequest;
import br.com.duotune.dto.MultiTuneMemoryDtos.CreatePhotoMessageRequest;
import br.com.duotune.dto.MultiTuneMemoryDtos.PhotoInfo;
import br.com.duotune.dto.MultiTuneMemoryDtos.PhotoMessageInfo;
import br.com.duotune.exception.ApplicationException;
import br.com.duotune.exception.BusinessException;
import br.com.duotune.exception.ErrorType;
import br.com.duotune.framework.model.ExperienceRecordType;
import br.com.duotune.framework.policy.ExperienceRecordingPolicy;
import br.com.duotune.model.MultiTuneGroup;
import br.com.duotune.model.MultiTuneMemoryAlbum;
import br.com.duotune.model.MultiTuneMemoryPhoto;
import br.com.duotune.model.MultiTunePhotoMessage;
import br.com.duotune.model.User;
import br.com.duotune.repository.MultiTuneGroupRepository;
import br.com.duotune.repository.MultiTuneMemoryAlbumRepository;
import br.com.duotune.repository.MultiTuneMemoryPhotoRepository;
import br.com.duotune.repository.MultiTunePhotoMessageRepository;
import br.com.duotune.repository.UserRepository;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@ConditionalOnProperty(name = "framework.instance", havingValue = "multitune")
public class MultiTuneMemoryAlbumService {
    private final UserRepository users;
    private final MultiTuneGroupRepository groups;
    private final MultiTuneMemoryAlbumRepository albums;
    private final MultiTuneMemoryPhotoRepository photos;
    private final MultiTunePhotoMessageRepository messages;
    private final ImageProcessingService images;
    private final ExperienceRecordingPolicy recordingPolicy;
    private final Clock clock;

    @Autowired
    public MultiTuneMemoryAlbumService(UserRepository users, MultiTuneGroupRepository groups,
            MultiTuneMemoryAlbumRepository albums, MultiTuneMemoryPhotoRepository photos,
            MultiTunePhotoMessageRepository messages, ImageProcessingService images,
            ExperienceRecordingPolicy recordingPolicy) {
        this(users, groups, albums, photos, messages, images, recordingPolicy, Clock.systemUTC());
    }

    public MultiTuneMemoryAlbumService(UserRepository users, MultiTuneGroupRepository groups,
            MultiTuneMemoryAlbumRepository albums, MultiTuneMemoryPhotoRepository photos,
            MultiTunePhotoMessageRepository messages, ImageProcessingService images,
            ExperienceRecordingPolicy recordingPolicy, Clock clock) {
        this.users = users;
        this.groups = groups;
        this.albums = albums;
        this.photos = photos;
        this.messages = messages;
        this.images = images;
        this.recordingPolicy = recordingPolicy;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<AlbumInfo> listAlbums(String email) {
        requireSupportedRecord(ExperienceRecordType.MEMORY_ALBUM);
        MultiTuneGroup group = activeGroup(user(email));
        return albums.findAllByGroup_IdOrderByCreatedAtAscIdAsc(group.getId())
                .stream().map(this::albumInfo).toList();
    }

    @Transactional
    public AlbumInfo createAlbum(String email, CreateAlbumRequest request) {
        requireSupportedRecord(ExperienceRecordType.MEMORY_ALBUM);
        User creator = user(email);
        MultiTuneGroup group = activeGroup(creator);
        String name = request == null || request.name() == null ? "" : request.name().trim();
        if (name.length() < 2 || name.length() > 100) {
            throw new BusinessException("INVALID_DATA", "O nome do álbum deve ter entre 2 e 100 caracteres.");
        }

        MultiTuneMemoryAlbum saved = albums.save(
                new MultiTuneMemoryAlbum(group, creator, name, clock.instant()));
        return albumInfo(saved);
    }

    @Transactional(readOnly = true)
    public List<PhotoInfo> listPhotos(String email, Long albumId) {
        requireSupportedRecord(ExperienceRecordType.MEMORY_ALBUM);
        MultiTuneGroup group = activeGroup(user(email));
        requireAlbum(albumId, group.getId());
        return photos.findAllByAlbum_IdOrderByCreatedAtAscIdAsc(albumId)
                .stream().map(this::photoInfo).toList();
    }

    @Transactional
    public PhotoInfo addPhoto(String email, Long albumId, MultipartFile image) throws IOException {
        requireSupportedRecord(ExperienceRecordType.MEMORY_ALBUM);
        User uploader = user(email);
        MultiTuneGroup group = activeGroup(uploader);
        MultiTuneMemoryAlbum album = requireAlbum(albumId, group.getId());
        String imageData = images.createMemoryImage(image);
        MultiTuneMemoryPhoto saved = photos.save(
                new MultiTuneMemoryPhoto(album, uploader, imageData, clock.instant()));
        return photoInfo(saved);
    }

    @Transactional(readOnly = true)
    public List<PhotoMessageInfo> listMessages(String email, Long albumId, Long photoId) {
        requireSupportedRecord(ExperienceRecordType.MEMORY_ALBUM);
        requireSupportedRecord(ExperienceRecordType.PHOTO_CONVERSATION);
        MultiTuneGroup group = activeGroup(user(email));
        requireAlbum(albumId, group.getId());
        requirePhoto(photoId, albumId);
        return messages.findAllByPhoto_IdOrderByCreatedAtAscIdAsc(photoId)
                .stream().map(this::messageInfo).toList();
    }

    @Transactional
    public PhotoMessageInfo addMessage(String email, Long albumId, Long photoId,
            CreatePhotoMessageRequest request) {
        requireSupportedRecord(ExperienceRecordType.MEMORY_ALBUM);
        requireSupportedRecord(ExperienceRecordType.PHOTO_CONVERSATION);
        User author = user(email);
        MultiTuneGroup group = activeGroup(author);
        requireAlbum(albumId, group.getId());
        MultiTuneMemoryPhoto photo = requirePhoto(photoId, albumId);
        String content = request == null || request.content() == null ? "" : request.content().trim();
        if (content.isEmpty() || content.length() > 1000) {
            throw new BusinessException("INVALID_DATA", "A mensagem deve ter entre 1 e 1000 caracteres.");
        }

        MultiTunePhotoMessage saved = messages.save(
                new MultiTunePhotoMessage(photo, author, content, clock.instant()));
        return messageInfo(saved);
    }

    private User user(String email) {
        return users.findByEmail(email)
                .orElseThrow(() -> new ApplicationException(ErrorType.UNAUTHENTICATED,
                        "Usuário não encontrado. Entre novamente."));
    }

    private MultiTuneGroup activeGroup(User user) {
        MultiTuneGroup group = groups.findCurrentByMemberUserId(user.getId())
                .orElseThrow(() -> new BusinessException("GROUP_NOT_FOUND",
                        "Você ainda não participa de um grupo MultiTune."));
        if (!group.isActive() || !group.hasValidParticipantCount()) {
            throw new BusinessException("GROUP_MIN_PARTICIPANTS_NOT_MET",
                    "O grupo precisa estar ativo, com 3 a 10 participantes, para acessar os álbuns.");
        }
        return group;
    }

    private void requireSupportedRecord(ExperienceRecordType type) {
        if (!recordingPolicy.supports(type)) {
            throw new BusinessException("FEATURE_NOT_SUPPORTED",
                    "Este tipo de registro não está disponível nesta instância MultiTune.");
        }
    }

    private MultiTuneMemoryAlbum requireAlbum(Long albumId, Long groupId) {
        return albums.findByIdAndGroup_Id(albumId, groupId)
                .orElseThrow(() -> new BusinessException("MULTITUNE_ALBUM_NOT_FOUND",
                        "Álbum do grupo não encontrado."));
    }

    private MultiTuneMemoryPhoto requirePhoto(Long photoId, Long albumId) {
        return photos.findByIdAndAlbum_Id(photoId, albumId)
                .orElseThrow(() -> new BusinessException("MULTITUNE_PHOTO_NOT_FOUND",
                        "Foto não encontrada neste álbum."));
    }

    private AlbumInfo albumInfo(MultiTuneMemoryAlbum album) {
        User creator = album.getCreatedBy();
        return new AlbumInfo(album.getId(), album.getGroup().getId(), album.getName(),
                creator.getId(), creator.getName(), album.getCreatedAt());
    }

    private PhotoInfo photoInfo(MultiTuneMemoryPhoto photo) {
        User uploader = photo.getUploadedBy();
        return new PhotoInfo(photo.getId(), photo.getAlbum().getId(), photo.getImageData(),
                uploader.getId(), uploader.getName(), photo.getCreatedAt());
    }

    private PhotoMessageInfo messageInfo(MultiTunePhotoMessage message) {
        User author = message.getAuthor();
        return new PhotoMessageInfo(message.getId(), message.getPhoto().getId(), message.getContent(),
                author.getId(), author.getName(), message.getCreatedAt());
    }
}
