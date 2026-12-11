package br.com.duotune.repository;

import br.com.duotune.model.MultiTuneMemoryAlbum;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MultiTuneMemoryAlbumRepository extends JpaRepository<MultiTuneMemoryAlbum, Long> {
    @EntityGraph(attributePaths = "createdBy")
    List<MultiTuneMemoryAlbum> findAllByGroup_IdOrderByCreatedAtAscIdAsc(Long groupId);

    @EntityGraph(attributePaths = "createdBy")
    Optional<MultiTuneMemoryAlbum> findByIdAndGroup_Id(Long id, Long groupId);
}
