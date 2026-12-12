package br.com.duotune.repository;

import br.com.duotune.model.MultiTuneMatch;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MultiTuneMatchRepository extends JpaRepository<MultiTuneMatch, Long> {
    List<MultiTuneMatch> findTop10ByGroupIdOrderByCalculatedAtDescIdDesc(Long groupId);
}
