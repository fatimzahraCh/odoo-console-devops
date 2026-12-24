package ma.emsi.odooassistant.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

import ma.emsi.odooassistant.dto.alert.AlertCountDto;
import ma.emsi.odooassistant.dto.alert.AlertDto;
import ma.emsi.odooassistant.dto.alert.AlertEvaluationDto;
import ma.emsi.odooassistant.service.AlertService;
import ma.emsi.odooassistant.security.AuthorizationRules;

@RestController
@RequestMapping("/api/alerts")
@PreAuthorize(AuthorizationRules.ADMIN)
public class AlertController {

    private final AlertService alertService;

    public AlertController(AlertService alertService) {
        this.alertService = alertService;
    }

    @GetMapping
    public List<AlertDto> list(@RequestParam(defaultValue = "false") boolean unread) {
        return alertService.list(unread);
    }

    @GetMapping("/unread-count")
    public AlertCountDto unreadCount() {
        return new AlertCountDto(alertService.unreadCount());
    }

    @PostMapping("/{id}/ack")
    public AlertDto acknowledge(@PathVariable Long id) {
        return alertService.acknowledge(id);
    }

    @PostMapping("/evaluate")
    public AlertEvaluationDto evaluate() {
        return new AlertEvaluationDto(alertService.evaluate());
    }
}
