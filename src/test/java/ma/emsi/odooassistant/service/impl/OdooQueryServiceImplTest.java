package ma.emsi.odooassistant.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.server.ResponseStatusException;

import ma.emsi.odooassistant.dto.report.ReportResponse;
import ma.emsi.odooassistant.entity.Role;
import ma.emsi.odooassistant.odoo.OdooJson2Client;
import ma.emsi.odooassistant.odoo.exception.OdooModelNotFoundException;
import ma.emsi.odooassistant.security.CurrentUser;
import ma.emsi.odooassistant.security.CurrentUserProvider;

class OdooQueryServiceImplTest {

    private OdooJson2Client client;
    private CurrentUserProvider currentUserProvider;
    private OdooQueryServiceImpl service;

    @BeforeEach
    void setUp() {
        client = mock(OdooJson2Client.class);
        currentUserProvider = mock(CurrentUserProvider.class);
        when(currentUserProvider.current()).thenReturn(new CurrentUser(1L, Role.ADMIN, null));
        service = new OdooQueryServiceImpl(client, currentUserProvider);
    }

    private void assertBadRequest(Executable action) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, action::run);
        assertEquals(400, ex.getStatusCode().value());
    }

    @Test
    void rejectsInvalidLimit() {
        assertBadRequest(() -> service.topProducts(51, null, null));
        assertBadRequest(() -> service.topProducts(0, null, null));
    }

    @Test
    void rejectsInvalidPeriod() {
        assertBadRequest(() -> service.salesReport("decade", null, null));
    }

    @Test
    void rejectsPartialDateRange() {
        assertBadRequest(() -> service.salesReport("month", "2026-01-01", null));
    }

    @Test
    void rejectsInvalidDate() {
        assertBadRequest(() -> service.salesReport("month", "2026-13-99", "2026-12-31"));
    }

    @Test
    void rejectsBlankProductQuery() {
        assertBadRequest(() -> service.productsSearch("   ", 20));
    }

    @Test
    void raisesModelNotFoundWhenModuleMissing() {
        when(client.modelExists("sale.order")).thenReturn(false);
        assertThrows(OdooModelNotFoundException.class,
                () -> service.salesReport("month", null, null));
    }

    @Test
    void mapsSalesReportGroups() {
        when(client.modelExists("sale.order")).thenReturn(true);
        Map<String, Object> group = new LinkedHashMap<>();
        group.put("date_order:month", "2026-01");
        group.put("amount_total", 1000.0);
        group.put("__count", 3);
        when(client.call(eq("sale.order"), eq("read_group"), any()))
                .thenReturn(new ArrayList<>(List.of(group)));

        ReportResponse response = service.salesReport("month", null, null);

        assertEquals(1, response.rows().size());
        Map<String, Object> row = response.rows().get(0);
        assertEquals("2026-01", row.get("period"));
        assertEquals(3, row.get("order_count"));
        assertEquals(1000.0, row.get("amount_total"));
        assertNotNull(response.chart());
        assertEquals(1, response.chart().series().get(0).data().size());
    }

    @Test
    void commercialSalesReportAddsOwnOdooUserFilter() {
        when(currentUserProvider.current()).thenReturn(new CurrentUser(1L, Role.COMMERCIAL, 17L));
        when(client.modelExists("sale.order")).thenReturn(true);
        when(client.call(eq("sale.order"), eq("read_group"), any())).thenReturn(List.of());

        service.salesReport("month", null, null);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        org.mockito.Mockito.verify(client).call(eq("sale.order"), eq("read_group"), captor.capture());
        List<?> domain = (List<?>) captor.getValue().get("domain");
        assertTrue(domain.contains(List.of("user_id", "=", 17L)));
    }

    @Test
    void directionSalesReportDoesNotAddUserFilter() {
        when(client.modelExists("sale.order")).thenReturn(true);
        when(client.call(eq("sale.order"), eq("read_group"), any())).thenReturn(List.of());

        service.salesReport("month", null, null);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        org.mockito.Mockito.verify(client).call(eq("sale.order"), eq("read_group"), captor.capture());
        List<?> domain = (List<?>) captor.getValue().get("domain");
        assertTrue(domain.stream().noneMatch(item -> item instanceof List<?> list
                && list.size() == 3 && "user_id".equals(list.get(0))));
    }

    @Test
    void commercialWithoutOdooLinkGetsEmptyReportWithMessage() {
        when(currentUserProvider.current()).thenReturn(new CurrentUser(1L, Role.COMMERCIAL, null));
        when(client.modelExists("sale.order")).thenReturn(true);

        ReportResponse response = service.salesReport("month", null, null);

        assertTrue(response.title().contains("Compte Odoo non lie"));
        assertTrue(response.rows().isEmpty());
        org.mockito.Mockito.verify(client, org.mockito.Mockito.never())
                .call(eq("sale.order"), eq("read_group"), any());
    }

    @Test
    void commercialCannotReadAnotherCommercialOrder() {
        when(currentUserProvider.current()).thenReturn(new CurrentUser(1L, Role.COMMERCIAL, 17L));
        when(client.modelExists("sale.order.line")).thenReturn(true);
        when(client.modelExists("sale.order")).thenReturn(true);
        when(client.call(eq("sale.order"), eq("search_read"), any())).thenReturn(List.of());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.orderLines(42L));

        assertEquals(404, ex.getStatusCode().value());
    }

    @Test
    void dashboardCountsNewCustomers() {
        when(client.modelExists("sale.order")).thenReturn(false);
        when(client.modelExists("crm.lead")).thenReturn(false);
        when(client.call(eq("res.partner"), eq("search_count"), any())).thenReturn(7);

        ReportResponse response = service.dashboard("month", null, null);

        Map<String, Object> newCustomers = response.rows().stream()
                .filter(r -> "Nouveaux clients".equals(r.get("metric")))
                .findFirst()
                .orElseThrow();
        assertEquals(7, newCustomers.get("value"));
        assertTrue(response.rows().size() >= 5);
    }

    @Test
    void rejectsInvalidCompareParams() {
        assertBadRequest(() -> service.compare("bogus", "month", "previous"));
        assertBadRequest(() -> service.compare("sales", "week", "previous"));
        assertBadRequest(() -> service.compare("sales", "month", "yesterday"));
    }

    @Test
    void compareSalesComputesTrendAndChart() {
        when(client.modelExists("sale.order")).thenReturn(true);

        Map<String, Object> cur = new LinkedHashMap<>();
        cur.put("date_order:month", "2026-12");
        cur.put("amount_total", 2000.0);
        cur.put("__count", 4);

        Map<String, Object> cmp = new LinkedHashMap<>();
        cmp.put("date_order:month", "2026-11");
        cmp.put("amount_total", 1000.0);
        cmp.put("__count", 2);

        when(client.call(eq("sale.order"), eq("read_group"), any()))
                .thenReturn(new ArrayList<>(List.of(cur)), new ArrayList<>(List.of(cmp)));

        ReportResponse response = service.compare("sales", "month", "previous");

        assertEquals(2000.0, rowValue(response, "Periode courante"));
        assertEquals(1000.0, rowValue(response, "Periode de comparaison"));
        assertEquals(1000.0, rowValue(response, "Difference"));
        assertEquals("100.0 %", rowValue(response, "Difference (%)"));
        assertEquals("hausse", rowValue(response, "Tendance"));
        assertNotNull(response.chart());
        assertEquals(2, response.chart().series().size());
        assertEquals(1, response.chart().labels().size());
    }

    @Test
    void rejectsInvalidDaysForDormant() {
        assertBadRequest(() -> service.dormantOpportunities(0, 10));
        assertBadRequest(() -> service.dormantOpportunities(4000, 10));
    }

    @Test
    void dormantOpportunitiesMarksInactiveLeads() {
        when(client.modelExists("crm.lead")).thenReturn(true);
        String last = LocalDate.now().minusDays(40).atStartOfDay()
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));

        Map<String, Object> lead = new LinkedHashMap<>();
        lead.put("id", 24);
        lead.put("name", "Big deal");
        lead.put("stage_id", List.of(2, "Qualified"));
        lead.put("partner_id", List.of(10, "Gemini Furniture"));
        lead.put("user_id", List.of(7, "Marc"));
        lead.put("expected_revenue", 5000.0);
        lead.put("probability", 40.0);
        lead.put("date_last_stage_update", last);

        when(client.call(eq("crm.lead"), eq("search_read"), any()))
                .thenReturn(new ArrayList<>(List.of(lead)));

        ReportResponse response = service.dormantOpportunities(30, 10);

        assertEquals(1, response.rows().size());
        Map<String, Object> row = response.rows().get(0);
        assertEquals(24L, row.get("id"));
        assertEquals("Gemini Furniture", row.get("partner"));
        assertEquals("Qualified", row.get("stage"));
        assertEquals(5000.0, row.get("revenue"));
        assertEquals(40L, row.get("days_inactive"));
        assertNotNull(response.chart());
    }

    @Test
    void lateDeliveriesComputesDaysLate() {
        when(client.modelExists("sale.order")).thenReturn(true);
        String commitment = LocalDate.now().minusDays(5).atStartOfDay()
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));

        Map<String, Object> order = new LinkedHashMap<>();
        order.put("id", 42);
        order.put("name", "S00042");
        order.put("partner_id", List.of(14, "The Jackson Group"));
        order.put("commitment_date", commitment);
        order.put("amount_total", 1283.4);

        when(client.call(eq("sale.order"), eq("search_read"), any()))
                .thenReturn(new ArrayList<>(List.of(order)));

        ReportResponse response = service.lateDeliveries(10);

        assertEquals(1, response.rows().size());
        Map<String, Object> row = response.rows().get(0);
        assertEquals(42L, row.get("id"));
        assertEquals(5L, row.get("days_late"));
        assertEquals(1283.4, row.get("amount"));
        assertNotNull(response.chart());
    }

    private static Object rowValue(ReportResponse report, String metric) {
        return report.rows().stream()
                .filter(r -> metric.equals(r.get("metric")))
                .findFirst()
                .map(r -> r.get("value"))
                .orElse(null);
    }

    @Test
    void rejectsInvalidDaysForAtRisk() {
        assertBadRequest(() -> service.customersAtRisk(0, 20));
        assertBadRequest(() -> service.customersAtRisk(5000, 20));
    }

    @Test
    void customersAtRiskScoresInactiveCustomers() {
        when(client.modelExists("sale.order")).thenReturn(true);
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        String last = LocalDate.now().minusDays(200).atStartOfDay().format(fmt);
        String first = LocalDate.now().minusDays(400).atStartOfDay().format(fmt);

        Map<String, Object> lastGroup = new LinkedHashMap<>();
        lastGroup.put("partner_id", List.of(10, "ACME"));
        lastGroup.put("amount_total", 1000.0);
        lastGroup.put("date_order", last);
        lastGroup.put("__count", 5);

        Map<String, Object> firstGroup = new LinkedHashMap<>();
        firstGroup.put("partner_id", List.of(10, "ACME"));
        firstGroup.put("date_order", first);

        Map<String, Object> last90 = new LinkedHashMap<>();
        last90.put("partner_id", List.of(10, "ACME"));
        last90.put("amount_total", 100.0);

        Map<String, Object> prev90 = new LinkedHashMap<>();
        prev90.put("partner_id", List.of(10, "ACME"));
        prev90.put("amount_total", 500.0);

        when(client.call(eq("sale.order"), eq("read_group"), any()))
                .thenReturn(new ArrayList<>(List.of(lastGroup)),
                        new ArrayList<>(List.of(firstGroup)),
                        new ArrayList<>(List.of(last90)),
                        new ArrayList<>(List.of(prev90)));

        ReportResponse response = service.customersAtRisk(90, 20);

        assertEquals(1, response.rows().size());
        Map<String, Object> row = response.rows().get(0);
        assertEquals(10L, row.get("id"));
        assertEquals("ACME", row.get("client"));
        assertEquals(200L, row.get("days_inactive"));
        assertEquals(-80.0, row.get("trend"));
        assertEquals(94.0, row.get("score"));
        assertEquals("eleve", row.get("level"));
        assertNotNull(response.chart());
    }

    @FunctionalInterface
    private interface Executable {
        void run();
    }
}
