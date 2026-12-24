package ma.emsi.odooassistant.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.server.ResponseStatusException;

import ma.emsi.odooassistant.dto.alert.AlertDto;
import ma.emsi.odooassistant.dto.report.ReportResponse;
import ma.emsi.odooassistant.entity.AlertEntity;
import ma.emsi.odooassistant.mapper.AlertMapper;
import ma.emsi.odooassistant.repository.AlertRepository;
import ma.emsi.odooassistant.service.OdooQueryService;

class AlertServiceImplTest {

    private AlertRepository repository;
    private AlertMapper mapper;
    private OdooQueryService odoo;
    private AlertServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = mock(AlertRepository.class);
        mapper = mock(AlertMapper.class);
        odoo = mock(OdooQueryService.class);
        service = new AlertServiceImpl(repository, mapper, odoo, 30, 1, 1, 30);
    }

    private static ReportResponse reportWithRows(int count) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            rows.add(Map.of("id", (long) i));
        }
        return new ReportResponse("test", List.of(), rows, null);
    }

    @Test
    void evaluateCreatesAlertsAboveThreshold() {
        when(odoo.dormantOpportunities(30, 50)).thenReturn(reportWithRows(2));
        when(odoo.lateDeliveries(50)).thenReturn(reportWithRows(3));
        when(repository.findFirstByTypeAndAcknowledgedFalseOrderByCreatedAtDesc(anyString()))
                .thenReturn(Optional.empty());

        int triggered = service.evaluate();

        assertEquals(2, triggered);
        ArgumentCaptor<AlertEntity> captor = ArgumentCaptor.forClass(AlertEntity.class);
        verify(repository, times(2)).save(captor.capture());
        List<AlertEntity> saved = captor.getAllValues();
        assertEquals("DORMANT_OPPORTUNITIES", saved.get(0).getType());
        assertEquals("CRITICAL", saved.get(0).getSeverity());
        assertEquals(2, saved.get(0).getValue());
        assertEquals("LATE_DELIVERIES", saved.get(1).getType());
        assertEquals("CRITICAL", saved.get(1).getSeverity());
        assertEquals(3, saved.get(1).getValue());
    }

    @Test
    void evaluateSkipsRulesBelowThreshold() {
        when(odoo.dormantOpportunities(30, 50)).thenReturn(reportWithRows(0));
        when(odoo.lateDeliveries(50)).thenReturn(reportWithRows(0));

        assertEquals(0, service.evaluate());
        verify(repository, never()).save(any(AlertEntity.class));
    }

    @Test
    void evaluateUpdatesExistingUnacknowledgedAlert() {
        AlertEntity existing = new AlertEntity();
        existing.setId(5L);
        when(odoo.dormantOpportunities(30, 50)).thenReturn(reportWithRows(4));
        when(odoo.lateDeliveries(50)).thenReturn(reportWithRows(0));
        when(repository.findFirstByTypeAndAcknowledgedFalseOrderByCreatedAtDesc("DORMANT_OPPORTUNITIES"))
                .thenReturn(Optional.of(existing));

        assertEquals(1, service.evaluate());
        assertEquals(4, existing.getValue());
        assertEquals("CRITICAL", existing.getSeverity());
        verify(repository, times(1)).save(existing);
    }

    @Test
    void acknowledgeMarksAlert() {
        AlertEntity entity = new AlertEntity();
        entity.setId(1L);
        AlertDto dto = new AlertDto(1L, "DORMANT_OPPORTUNITIES", "WARNING",
                "titre", "message", 1, null, true);
        when(repository.findById(1L)).thenReturn(Optional.of(entity));
        when(repository.save(entity)).thenReturn(entity);
        when(mapper.toDto(entity)).thenReturn(dto);

        AlertDto result = service.acknowledge(1L);

        assertTrue(entity.isAcknowledged());
        assertEquals(dto, result);
    }

    @Test
    void acknowledgeMissingAlertThrows404() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.acknowledge(99L));
        assertEquals(404, ex.getStatusCode().value());
    }
}
