package br.com.duotune.repository;

import br.com.duotune.model.MultiTunePhotoMessage;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MultiTunePhotoMessageRepository extends JpaRepository<MultiTunePhotoMessage, Long> {
    @EntityGraph(attributePaths = "author")
    List<MultiTunePhotoMessage> findAllByPhoto_IdOrderByCreatedAtAscIdAsc(Long photoId);
}
