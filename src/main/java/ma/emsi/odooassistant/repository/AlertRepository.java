package ma.emsi.odooassistant.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import ma.emsi.odooassistant.entity.AlertEntity;

public interface AlertRepository extends JpaRepository<AlertEntity, Long> {

    List<AlertEntity> findAllByOrderByCreatedAtDescIdDesc();

    List<AlertEntity> findByAcknowledgedFalseOrderByCreatedAtDescIdDesc();

    long countByAcknowledgedFalse();

    Optional<AlertEntity> findFirstByTypeAndAcknowledgedFalseOrderByCreatedAtDesc(String type);

    void deleteByCreatedAtBefore(LocalDateTime cutoff);
}
