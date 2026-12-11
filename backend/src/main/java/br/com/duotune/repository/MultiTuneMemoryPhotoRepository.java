package br.com.duotune.repository;

import br.com.duotune.model.MultiTuneMemoryPhoto;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MultiTuneMemoryPhotoRepository extends JpaRepository<MultiTuneMemoryPhoto, Long> {
    @EntityGraph(attributePaths = { "uploadedBy", "album" })
    List<MultiTuneMemoryPhoto> findAllByAlbum_IdOrderByCreatedAtAscIdAsc(Long albumId);

    @EntityGraph(attributePaths = { "uploadedBy", "album" })
    Optional<MultiTuneMemoryPhoto> findByIdAndAlbum_Id(Long id, Long albumId);
}
