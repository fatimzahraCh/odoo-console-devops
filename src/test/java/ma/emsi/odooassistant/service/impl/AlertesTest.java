package ma.emsi.odooassistant.service.impl;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import ma.emsi.odooassistant.config.AlertScheduler;
import ma.emsi.odooassistant.dto.alert.AlertDto;
import ma.emsi.odooassistant.dto.report.ReportResponse;
import ma.emsi.odooassistant.entity.AlertEntity;
import ma.emsi.odooassistant.mapper.AlertMapper;
import ma.emsi.odooassistant.repository.AlertRepository;
import ma.emsi.odooassistant.service.AlertService;
import ma.emsi.odooassistant.service.OdooQueryService;

class AlertesTest {

    private final AlertRepository repository = mock(AlertRepository.class);
    private final AlertMapper mapper = mock(AlertMapper.class);
    private final OdooQueryService rapports = mock(OdooQueryService.class);
    private final AlertServiceImpl service = new AlertServiceImpl(repository, mapper, rapports, 30, 1, 1, 30);

    @Test
    void laListePeutSeLimiterAuxAlertesNonLues() {
        List<AlertEntity> toutes = List.of(new AlertEntity(), new AlertEntity());
        List<AlertEntity> nonLues = List.of(new AlertEntity());
        List<AlertDto> dtoToutes = List.of(alerte(1), alerte(2));
        List<AlertDto> dtoNonLues = List.of(alerte(3));
        when(repository.findAllByOrderByCreatedAtDescIdDesc()).thenReturn(toutes);
        when(repository.findByAcknowledgedFalseOrderByCreatedAtDescIdDesc()).thenReturn(nonLues);
        when(mapper.toDtoList(toutes)).thenReturn(dtoToutes);
        when(mapper.toDtoList(nonLues)).thenReturn(dtoNonLues);

        assertSame(dtoToutes, service.list(false));
        assertSame(dtoNonLues, service.list(true));
    }

    @Test
    void leNombreDAlertesNonLuesVientDuDepot() {
        when(repository.countByAcknowledgedFalse()).thenReturn(4L);
        assertEquals(4L, service.unreadCount());
    }

    @Test
    void uneSeuleOpportuniteDormanteDonneUnAvertissement() {
        when(rapports.dormantOpportunities(30, 50))
                .thenReturn(new ReportResponse("test", List.of(), List.of(Map.of("id", 1L)), null));
        when(rapports.lateDeliveries(50)).thenReturn(new ReportResponse("test", List.of(), List.of(), null));
        when(repository.findFirstByTypeAndAcknowledgedFalseOrderByCreatedAtDesc(any())).thenReturn(Optional.empty());

        service.evaluate();

        ArgumentCaptor<AlertEntity> enregistree = ArgumentCaptor.forClass(AlertEntity.class);
        verify(repository).save(enregistree.capture());
        AlertEntity alerte = enregistree.getValue();
        assertEquals("WARNING", alerte.getSeverity());
        assertEquals("Opportunites dormantes", alerte.getTitle());
        assertTrue(alerte.getMessage().startsWith("1 opportunite(s)"));
        assertNotNull(alerte.getCreatedAt());
        assertFalse(alerte.isAcknowledged());
    }

    @Test
    void lEvaluationPlanifieeSurvitAUneErreur() {
        AlertService alertes = mock(AlertService.class);
        AlertScheduler planificateur = new AlertScheduler(alertes);

        planificateur.evaluate();
        when(alertes.evaluate()).thenThrow(new IllegalStateException("Odoo arrete"));

        assertDoesNotThrow(planificateur::evaluate);
    }

    private static AlertDto alerte(long id) {
        return new AlertDto(id, "TEST", "WARNING", "titre", "message", 1, null, false);
    }
}
