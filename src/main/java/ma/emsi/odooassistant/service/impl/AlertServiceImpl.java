package ma.emsi.odooassistant.service.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import ma.emsi.odooassistant.dto.alert.AlertDto;
import ma.emsi.odooassistant.entity.AlertEntity;
import ma.emsi.odooassistant.mapper.AlertMapper;
import ma.emsi.odooassistant.repository.AlertRepository;
import ma.emsi.odooassistant.service.AlertService;
import ma.emsi.odooassistant.service.OdooQueryService;

@Service
public class AlertServiceImpl implements AlertService {

    private static final Logger log = LoggerFactory.getLogger(AlertServiceImpl.class);
    private static final int RULE_LIMIT = 50;

    private final AlertRepository repository;
    private final AlertMapper mapper;
    private final OdooQueryService odooQueryService;
    private final int dormantDays;
    private final int dormantThreshold;
    private final int lateThreshold;
    private final int retentionDays;

    public AlertServiceImpl(AlertRepository repository,
                            AlertMapper mapper,
                            OdooQueryService odooQueryService,
                            @Value("${alerts.dormant.days:30}") int dormantDays,
                            @Value("${alerts.dormant.threshold:1}") int dormantThreshold,
                            @Value("${alerts.late.threshold:1}") int lateThreshold,
                            @Value("${alerts.retention-days:30}") int retentionDays) {
        this.repository = repository;
        this.mapper = mapper;
        this.odooQueryService = odooQueryService;
        this.dormantDays = dormantDays;
        this.dormantThreshold = dormantThreshold;
        this.lateThreshold = lateThreshold;
        this.retentionDays = retentionDays;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AlertDto> list(boolean onlyUnacknowledged) {
        List<AlertEntity> entities = onlyUnacknowledged
                ? repository.findByAcknowledgedFalseOrderByCreatedAtDescIdDesc()
                : repository.findAllByOrderByCreatedAtDescIdDesc();
        return mapper.toDtoList(entities);
    }

    @Override
    @Transactional(readOnly = true)
    public long unreadCount() {
        return repository.countByAcknowledgedFalse();
    }

    @Override
    @Transactional
    public AlertDto acknowledge(Long id) {
        AlertEntity entity = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Alerte introuvable."));
        entity.setAcknowledged(true);
        return mapper.toDto(repository.save(entity));
    }

    @Override
    @Transactional
    public int evaluate() {
        int triggered = 0;

        int dormant = odooQueryService.dormantOpportunities(dormantDays, RULE_LIMIT).rows().size();
        if (dormant >= dormantThreshold) {
            upsert("DORMANT_OPPORTUNITIES", severity(dormant, dormantThreshold),
                    "Opportunites dormantes",
                    dormant + " opportunite(s) sans activite depuis plus de " + dormantDays + " jours.",
                    dormant);
            triggered++;
        }

        int late = odooQueryService.lateDeliveries(RULE_LIMIT).rows().size();
        if (late >= lateThreshold) {
            upsert("LATE_DELIVERIES", severity(late, lateThreshold),
                    "Livraisons en retard",
                    late + " commande(s) depassent leur date de livraison prevue.",
                    late);
            triggered++;
        }

        repository.deleteByCreatedAtBefore(LocalDateTime.now().minusDays(retentionDays));
        log.info("Evaluation des alertes terminee: {} regle(s) declenchee(s).", triggered);
        return triggered;
    }

    private void upsert(String type, String severity, String title, String message, int value) {
        AlertEntity entity = repository.findFirstByTypeAndAcknowledgedFalseOrderByCreatedAtDesc(type)
                .orElseGet(AlertEntity::new);
        entity.setType(type);
        entity.setSeverity(severity);
        entity.setTitle(title);
        entity.setMessage(message);
        entity.setValue(value);
        entity.setCreatedAt(LocalDateTime.now());
        entity.setAcknowledged(false);
        repository.save(entity);
    }

    private static String severity(int value, int threshold) {
        return value >= threshold * 2 ? "CRITICAL" : "WARNING";
    }
}
