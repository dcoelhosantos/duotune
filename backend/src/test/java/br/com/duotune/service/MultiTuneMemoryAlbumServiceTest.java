package br.com.duotune.service;

import br.com.duotune.dto.MultiTuneMemoryDtos.CreateAlbumRequest;
import br.com.duotune.dto.MultiTuneMemoryDtos.CreatePhotoMessageRequest;
import br.com.duotune.exception.BusinessException;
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
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class MultiTuneMemoryAlbumServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-10T18:00:00Z");

    private UserRepository users;
    private MultiTuneGroupRepository groups;
    private MultiTuneMemoryAlbumRepository albums;
    private MultiTuneMemoryPhotoRepository photos;
    private MultiTunePhotoMessageRepository messages;
    private ImageProcessingService images;
    private ExperienceRecordingPolicy recordingPolicy;
    private MultiTuneMemoryAlbumService service;
    private MultiTuneGroup activeGroup;
    private User firstUser;
    private Map<String, User> storedUsersByEmail;
    private Map<Long, MultiTuneMemoryAlbum> storedAlbums;
    private Map<Long, MultiTuneMemoryPhoto> storedPhotos;
    private AtomicReference<MultiTunePhotoMessage> savedMessage;
    private List<MultiTunePhotoMessage> storedMessages;
    private MultiTuneGroup otherGroup;
    private AtomicLong ids;

    @BeforeEach
    void setUp() throws Exception {
        users = mock(UserRepository.class);
        groups = mock(MultiTuneGroupRepository.class);
        albums = mock(MultiTuneMemoryAlbumRepository.class);
        photos = mock(MultiTuneMemoryPhotoRepository.class);
        messages = mock(MultiTunePhotoMessageRepository.class);
        images = mock(ImageProcessingService.class);
        recordingPolicy = mock(ExperienceRecordingPolicy.class);
        when(recordingPolicy.supports(any(ExperienceRecordType.class))).thenReturn(true);
        storedUsersByEmail = new HashMap<>();
        storedAlbums = new HashMap<>();
        storedPhotos = new HashMap<>();
        savedMessage = new AtomicReference<>();
        storedMessages = new ArrayList<>();
        ids = new AtomicLong(100L);

        firstUser = user(1L, "ana@multitune.com", "Ana");
        User secondUser = user(2L, "bia@multitune.com", "Bia");
        User thirdUser = user(3L, "caio@multitune.com", "Caio");
        User fourthUser = user(4L, "duda@multitune.com", "Duda");
        User fifthUser = user(5L, "enzo@multitune.com", "Enzo");
        User sixthUser = user(6L, "fabi@multitune.com", "Fabi");
        storedUsersByEmail.put(firstUser.getEmail(), firstUser);
        storedUsersByEmail.put(secondUser.getEmail(), secondUser);
        storedUsersByEmail.put(thirdUser.getEmail(), thirdUser);
        storedUsersByEmail.put(fourthUser.getEmail(), fourthUser);
        storedUsersByEmail.put(fifthUser.getEmail(), fifthUser);
        storedUsersByEmail.put(sixthUser.getEmail(), sixthUser);
        activeGroup = new MultiTuneGroup();
        activeGroup.setId(50L);
        activeGroup.setName("Amigos");
        activeGroup.addMember(firstUser, NOW);
        activeGroup.addMember(secondUser, NOW.plusSeconds(1));
        activeGroup.addMember(thirdUser, NOW.plusSeconds(2));
        otherGroup = new MultiTuneGroup();
        otherGroup.setId(60L);
        otherGroup.setName("Outro grupo");
        otherGroup.addMember(fourthUser, NOW);
        otherGroup.addMember(fifthUser, NOW.plusSeconds(1));
        otherGroup.addMember(sixthUser, NOW.plusSeconds(2));

        when(users.findByEmail(anyString())).thenAnswer(invocation ->
                Optional.ofNullable(storedUsersByEmail.get(invocation.getArgument(0))));
        when(groups.findCurrentByMemberUserId(anyLong())).thenAnswer(invocation -> {
            Long userId = invocation.getArgument(0);
            if (activeGroup.containsUser(userId)) return Optional.of(activeGroup);
            if (otherGroup.containsUser(userId)) return Optional.of(otherGroup);
            return Optional.empty();
        });
        when(albums.findAllByGroup_IdOrderByCreatedAtAscIdAsc(anyLong())).thenAnswer(invocation ->
                storedAlbums.values().stream()
                        .filter(album -> album.getGroup().getId().equals(invocation.getArgument(0)))
                        .toList());
        when(albums.save(any(MultiTuneMemoryAlbum.class))).thenAnswer(invocation -> {
            MultiTuneMemoryAlbum album = invocation.getArgument(0);
            album.setId(ids.incrementAndGet());
            storedAlbums.put(album.getId(), album);
            return album;
        });
        when(albums.findByIdAndGroup_Id(anyLong(), anyLong())).thenAnswer(invocation -> {
            MultiTuneMemoryAlbum album = storedAlbums.get(invocation.getArgument(0));
            Long groupId = invocation.getArgument(1);
            return album != null && album.getGroup().getId().equals(groupId)
                    ? Optional.of(album)
                    : Optional.empty();
        });
        when(photos.save(any(MultiTuneMemoryPhoto.class))).thenAnswer(invocation -> {
            MultiTuneMemoryPhoto photo = invocation.getArgument(0);
            photo.setId(ids.incrementAndGet());
            storedPhotos.put(photo.getId(), photo);
            return photo;
        });
        when(photos.findByIdAndAlbum_Id(anyLong(), anyLong())).thenAnswer(invocation -> {
            MultiTuneMemoryPhoto photo = storedPhotos.get(invocation.getArgument(0));
            Long albumId = invocation.getArgument(1);
            return photo != null && photo.getAlbum().getId().equals(albumId)
                    ? Optional.of(photo)
                    : Optional.empty();
        });
        when(photos.findAllByAlbum_IdOrderByCreatedAtAscIdAsc(anyLong())).thenAnswer(invocation -> {
            Long albumId = invocation.getArgument(0);
            return storedPhotos.values().stream()
                    .filter(photo -> photo.getAlbum().getId().equals(albumId))
                    .toList();
        });
        when(messages.save(any(MultiTunePhotoMessage.class))).thenAnswer(invocation -> {
            MultiTunePhotoMessage message = invocation.getArgument(0);
            message.setId(ids.incrementAndGet());
            savedMessage.set(message);
            storedMessages.add(message);
            return message;
        });
        when(messages.findAllByPhoto_IdOrderByCreatedAtAscIdAsc(anyLong())).thenAnswer(invocation -> {
            Long photoId = invocation.getArgument(0);
            return storedMessages.stream()
                    .filter(message -> message.getPhoto().getId().equals(photoId))
                    .toList();
        });
        when(images.createMemoryImage(any())).thenReturn("data:image/jpeg;base64,photo");

        service = new MultiTuneMemoryAlbumService(users, groups, albums, photos, messages, images,
                recordingPolicy, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void persistsAlbumPhotoAndMessageInTheCurrentGroupHierarchy() throws Exception {
        var albumInfo = service.createAlbum(firstUser.getEmail(), new CreateAlbumRequest("  Viagens  "));
        var image = new MockMultipartFile("image", "foto.jpg", "image/jpeg", new byte[] { 1, 2, 3 });
        var photoInfo = service.addPhoto(firstUser.getEmail(), albumInfo.id(), image);
        var messageInfo = service.addMessage(firstUser.getEmail(), albumInfo.id(), photoInfo.id(),
                new CreatePhotoMessageRequest("  Que dia bom!  "));

        MultiTuneMemoryAlbum album = storedAlbums.get(albumInfo.id());
        MultiTuneMemoryPhoto photo = storedPhotos.get(photoInfo.id());
        assertSame(activeGroup, album.getGroup());
        assertSame(firstUser, album.getCreatedBy());
        assertSame(album, photo.getAlbum());
        assertSame(firstUser, photo.getUploadedBy());
        assertSame(photo, savedMessage.get().getPhoto());
        assertSame(firstUser, savedMessage.get().getAuthor());
        assertEquals("Que dia bom!", messageInfo.content());
        assertEquals(albumInfo.id(), photoInfo.albumId());
        assertEquals(photoInfo.id(), messageInfo.photoId());
    }

    @Test
    void allowsMoreThanOneAlbumForTheSameGroup() {
        var firstAlbum = service.createAlbum(firstUser.getEmail(), new CreateAlbumRequest("Viagens"));
        var secondAlbum = service.createAlbum(firstUser.getEmail(), new CreateAlbumRequest("Shows"));

        var listed = service.listAlbums(firstUser.getEmail());

        assertNotEquals(firstAlbum.id(), secondAlbum.id());
        assertEquals(2, listed.size());
        assertTrue(listed.stream().allMatch(album -> album.groupId().equals(activeGroup.getId())));
    }

    @Test
    void doesNotAllowFormingGroupsToAccessAlbums() {
        activeGroup.removeMember(3L, NOW.plusSeconds(3));

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.createAlbum(firstUser.getEmail(), new CreateAlbumRequest("Memórias")));

        assertEquals("GROUP_MIN_PARTICIPANTS_NOT_MET", error.getCode());
        verify(albums, never()).save(any(MultiTuneMemoryAlbum.class));
    }

    @Test
    void rejectsMessagesForPhotosOutsideTheRequestedAlbum() throws Exception {
        var firstAlbum = service.createAlbum(firstUser.getEmail(), new CreateAlbumRequest("Viagens"));
        var secondAlbum = service.createAlbum(firstUser.getEmail(), new CreateAlbumRequest("Shows"));
        var image = new MockMultipartFile("image", "foto.jpg", "image/jpeg", new byte[] { 1 });
        var photoInfo = service.addPhoto(firstUser.getEmail(), firstAlbum.id(), image);

        BusinessException addError = assertThrows(BusinessException.class,
                () -> service.addMessage(firstUser.getEmail(), secondAlbum.id(), photoInfo.id(),
                        new CreatePhotoMessageRequest("Mensagem")));
        BusinessException listError = assertThrows(BusinessException.class,
                () -> service.listMessages(firstUser.getEmail(), secondAlbum.id(), photoInfo.id()));

        assertEquals("MULTITUNE_PHOTO_NOT_FOUND", addError.getCode());
        assertEquals("MULTITUNE_PHOTO_NOT_FOUND", listError.getCode());
        verify(messages, never()).save(any(MultiTunePhotoMessage.class));
    }

    @Test
    void listsPhotosAndMessagesAndIsolatesContentBetweenGroups() throws Exception {
        var firstAlbum = service.createAlbum(firstUser.getEmail(), new CreateAlbumRequest("Viagens"));
        var secondAlbum = service.createAlbum("duda@multitune.com", new CreateAlbumRequest("Shows"));
        var image = new MockMultipartFile("image", "foto.jpg", "image/jpeg", new byte[] { 1 });
        var firstPhoto = service.addPhoto(firstUser.getEmail(), firstAlbum.id(), image);
        var secondPhoto = service.addPhoto("duda@multitune.com", secondAlbum.id(), image);
        service.addMessage(firstUser.getEmail(), firstAlbum.id(), firstPhoto.id(),
                new CreatePhotoMessageRequest("Memória da viagem"));
        service.addMessage("duda@multitune.com", secondAlbum.id(), secondPhoto.id(),
                new CreatePhotoMessageRequest("Memória do show"));

        assertEquals(List.of(firstPhoto.id()), service.listPhotos(firstUser.getEmail(), firstAlbum.id()).stream()
                .map(photo -> photo.id()).toList());
        assertEquals("Memória da viagem", service.listMessages(firstUser.getEmail(), firstAlbum.id(), firstPhoto.id())
                .get(0).content());
        assertEquals(List.of(secondPhoto.id()), service.listPhotos("duda@multitune.com", secondAlbum.id()).stream()
                .map(photo -> photo.id()).toList());
        assertEquals("Memória do show", service.listMessages("duda@multitune.com", secondAlbum.id(), secondPhoto.id())
                .get(0).content());

        BusinessException albumError = assertThrows(BusinessException.class,
                () -> service.listPhotos("duda@multitune.com", firstAlbum.id()));
        BusinessException photoError = assertThrows(BusinessException.class,
                () -> service.listMessages("duda@multitune.com", secondAlbum.id(), firstPhoto.id()));
        assertEquals("MULTITUNE_ALBUM_NOT_FOUND", albumError.getCode());
        assertEquals("MULTITUNE_PHOTO_NOT_FOUND", photoError.getCode());
    }

    @Test
    void respectsTheMultiTuneExperiencePolicyForPhotoConversations() {
        when(recordingPolicy.supports(ExperienceRecordType.PHOTO_CONVERSATION)).thenReturn(false);

        BusinessException listError = assertThrows(BusinessException.class,
                () -> service.listMessages(firstUser.getEmail(), 1L, 1L));
        BusinessException addError = assertThrows(BusinessException.class,
                () -> service.addMessage(firstUser.getEmail(), 1L, 1L,
                        new CreatePhotoMessageRequest("Mensagem")));

        assertEquals("FEATURE_NOT_SUPPORTED", listError.getCode());
        assertEquals("FEATURE_NOT_SUPPORTED", addError.getCode());
        verify(groups, never()).findCurrentByMemberUserId(anyLong());
    }

    @Test
    void photoConversationsAlsoRequireMemoryAlbumsToBeSupported() {
        when(recordingPolicy.supports(ExperienceRecordType.MEMORY_ALBUM)).thenReturn(false);

        BusinessException listError = assertThrows(BusinessException.class,
                () -> service.listMessages(firstUser.getEmail(), 1L, 1L));
        BusinessException addError = assertThrows(BusinessException.class,
                () -> service.addMessage(firstUser.getEmail(), 1L, 1L,
                        new CreatePhotoMessageRequest("Mensagem")));

        assertEquals("FEATURE_NOT_SUPPORTED", listError.getCode());
        assertEquals("FEATURE_NOT_SUPPORTED", addError.getCode());
        verify(groups, never()).findCurrentByMemberUserId(anyLong());
    }

    private User user(Long id, String email, String name) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setName(name);
        return user;
    }
}
