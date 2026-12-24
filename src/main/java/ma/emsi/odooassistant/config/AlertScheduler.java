package ma.emsi.odooassistant.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import ma.emsi.odooassistant.service.AlertService;

@Component
@ConditionalOnProperty(name = "alerts.enabled", havingValue = "true", matchIfMissing = true)
public class AlertScheduler {

    private static final Logger log = LoggerFactory.getLogger(AlertScheduler.class);

    private final AlertService alertService;

    public AlertScheduler(AlertService alertService) {
        this.alertService = alertService;
    }

    @Scheduled(fixedDelayString = "${alerts.evaluation-interval-ms:3600000}",
            initialDelayString = "${alerts.initial-delay-ms:20000}")
    public void evaluate() {
        try {
            alertService.evaluate();
        } catch (RuntimeException ex) {
            log.warn("Evaluation planifiee des alertes ignoree: {}", ex.getMessage());
        }
    }
}
