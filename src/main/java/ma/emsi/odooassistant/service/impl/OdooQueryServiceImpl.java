package ma.emsi.odooassistant.service.impl;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import ma.emsi.odooassistant.dto.report.ChartData;
import ma.emsi.odooassistant.dto.report.ChartSeries;
import ma.emsi.odooassistant.dto.report.ReportColumn;
import ma.emsi.odooassistant.dto.report.ReportResponse;
import ma.emsi.odooassistant.odoo.OdooJson2Client;
import ma.emsi.odooassistant.odoo.exception.OdooModelNotFoundException;
import ma.emsi.odooassistant.entity.Role;
import ma.emsi.odooassistant.security.CurrentUser;
import ma.emsi.odooassistant.security.CurrentUserProvider;
import ma.emsi.odooassistant.service.OdooQueryService;

@Service
public class OdooQueryServiceImpl implements OdooQueryService {

    private static final int MAX_LIMIT = 50;
    private static final int GROUP_LIMIT = 100;
    private static final int RISK_GROUP_LIMIT = 500;
    private static final int TREND_DAYS = 90;
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final List<String> SALE_STATES = List.of("sale", "done");
    private static final Set<String> PERIODS = Set.of("week", "month", "year");
    private static final Set<String> COMPARE_METRICS = Set.of("sales", "orders", "avg_basket", "new_customers");
    private static final Set<String> COMPARE_PERIODS = Set.of("month", "quarter", "year");
    private static final Set<String> COMPARE_MODES = Set.of("previous", "last_year");
    private static final int COMPARE_GROUP_LIMIT = 100;
    private static final String NO_VALUE = "Non affecte";

    private final OdooJson2Client odooJson2Client;
    private final CurrentUserProvider currentUserProvider;

    public OdooQueryServiceImpl(OdooJson2Client odooJson2Client,
                                CurrentUserProvider currentUserProvider) {
        this.odooJson2Client = odooJson2Client;
        this.currentUserProvider = currentUserProvider;
    }

    @Override
    public ReportResponse dashboard(String period, String from, String to) {
        Range range = resolveRange(period, from, to);

        double sales = 0;
        int orderCount = 0;
        boolean salesAvailable = odooJson2Client.modelExists("sale.order");
        if (salesAvailable) {
            List<Map<String, Object>> groups = readGroup("sale.order", dateStateDomain(range),
                    List.of("amount_total:sum"), List.of("state"), GROUP_LIMIT, null);
            for (Map<String, Object> g : groups) {
                sales += toDouble(g.get("amount_total"));
                orderCount += toInt(g.get("__count"));
            }
        }
        double avgBasket = orderCount > 0 ? sales / orderCount : 0d;

        double previousSales = 0;
        if (salesAvailable) {
            Range previous = previousRange(range);
            List<Map<String, Object>> groups = readGroup("sale.order", dateStateDomain(previous),
                    List.of("amount_total:sum"), List.of("state"), GROUP_LIMIT, null);
            for (Map<String, Object> g : groups) {
                previousSales += toDouble(g.get("amount_total"));
            }
        }
        double variation = previousSales > 0 ? (sales - previousSales) / previousSales * 100d : 0d;

        int newCustomers = searchCount("res.partner", dateDomain("create_date", range));

        int openOpportunities = 0;
        double pipeline = 0;
        double conversion = 0;
        boolean crmAvailable = odooJson2Client.modelExists("crm.lead");
        if (crmAvailable) {
            List<Object> oppDomain = List.of(List.<Object>of("type", "=", "opportunity"));
            openOpportunities = searchCount("crm.lead", oppDomain);
            List<Map<String, Object>> stages = readGroup("crm.lead", oppDomain,
                    List.of("expected_revenue:sum"), List.of("stage_id"), GROUP_LIMIT, null);
            for (Map<String, Object> g : stages) {
                pipeline += toDouble(g.get("expected_revenue"));
            }
            if (openOpportunities > 0) {
                int won = searchCount("crm.lead", List.of(
                        List.<Object>of("type", "=", "opportunity"),
                        List.<Object>of("stage_id.is_won", "=", true)));
                conversion = (double) won / openOpportunities * 100d;
            }
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        rows.add(kpi("Ventes de la periode", round2(sales)));
        rows.add(kpi("Nb de commandes", orderCount));
        rows.add(kpi("Panier moyen", round2(avgBasket)));
        rows.add(kpi("Nouveaux clients", newCustomers));
        rows.add(kpi("Opportunites ouvertes", openOpportunities));
        rows.add(kpi("Montant du pipeline", round2(pipeline)));
        rows.add(kpi("Taux de conversion CRM (%)", round2(conversion)));
        rows.add(kpi("Variation CA vs periode precedente (%)", round2(variation)));

        ChartData chart = null;
        if (salesAvailable) {
            LocalDate today = LocalDate.now();
            LocalDate chartStart = today.withDayOfMonth(1).minusMonths(5);
            List<Object> domain = List.of(
                    List.<Object>of("state", "in", SALE_STATES),
                    List.<Object>of("date_order", ">=", fmtStart(chartStart)),
                    List.<Object>of("date_order", "<=", fmtEnd(today)));
            List<Map<String, Object>> months = readGroup("sale.order", domain,
                    List.of("amount_total:sum"), List.of("date_order:month"), 12, "date_order asc");
            List<String> labels = new ArrayList<>();
            List<Object> data = new ArrayList<>();
            for (Map<String, Object> g : months) {
                labels.add(String.valueOf(groupValue(g, "date_order:month", "date_order")));
                data.add(toDouble(g.get("amount_total")));
            }
            if (!labels.isEmpty()) {
                chart = new ChartData("line", labels, List.of(new ChartSeries("CA", data)));
            }
        }

        return new ReportResponse(
                scopedTitle("Tableau de bord - " + range.label()),
                List.of(new ReportColumn("metric", "Indicateur", "string"),
                        new ReportColumn("value", "Valeur", "number")),
                rows,
                chart);
    }

    @Override
    public ReportResponse salesReport(String period, String from, String to) {
        Range range = resolveRange(period, from, to);
        requireModel("sale.order", "Ventes (sale)");

        String groupBy = "date_order:" + range.granularity();
        List<Map<String, Object>> groups = readGroup("sale.order", dateStateDomain(range),
                List.of("amount_total:sum"), List.of(groupBy), GROUP_LIMIT, "date_order asc");

        List<Map<String, Object>> rows = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        List<Object> amounts = new ArrayList<>();
        List<Object> counts = new ArrayList<>();
        for (Map<String, Object> g : groups) {
            String label = String.valueOf(groupValue(g, groupBy, "date_order"));
            double amount = toDouble(g.get("amount_total"));
            int count = toInt(g.get("__count"));
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("period", label);
            row.put("order_count", count);
            row.put("amount_total", amount);
            rows.add(row);
            labels.add(label);
            amounts.add(amount);
            counts.add(count);
        }

        ChartData chart = labels.isEmpty() ? null : new ChartData("bar", labels, List.of(
                new ChartSeries("CA", amounts),
                new ChartSeries("Commandes", counts)));

        return new ReportResponse(
                scopedTitle("Rapport de ventes - " + range.label()),
                List.of(new ReportColumn("period", "Periode", "string"),
                        new ReportColumn("order_count", "Commandes", "int"),
                        new ReportColumn("amount_total", "CA", "number")),
                rows,
                chart);
    }

    @Override
    public ReportResponse topProducts(int limit, String from, String to) {
        validateLimit(limit);
        Range range = resolveRange(null, from, to);
        requireModel("sale.order.line", "Ventes (sale)");

        List<Object> domain = List.of(
                List.<Object>of("order_id.state", "in", SALE_STATES),
                List.<Object>of("order_id.date_order", ">=", range.from()),
                List.<Object>of("order_id.date_order", "<=", range.to()));
        List<Map<String, Object>> groups = readGroup("sale.order.line", domain,
                List.of("product_uom_qty:sum", "price_subtotal:sum"), List.of("product_id"), GROUP_LIMIT, null);

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> g : groups) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", m2oId(g.get("product_id")));
            row.put("product", m2oLabel(g.get("product_id")));
            row.put("qty", toDouble(g.get("product_uom_qty")));
            row.put("amount", toDouble(g.get("price_subtotal")));
            rows.add(row);
        }
        rows.sort(Comparator.comparingDouble(r -> -toDouble(r.get("amount"))));
        rows = truncate(rows, limit);

        return new ReportResponse(
                scopedTitle("Top produits - " + range.label()),
                List.of(new ReportColumn("id", "", "hidden"),
                        new ReportColumn("product", "Produit", "string"),
                        new ReportColumn("qty", "Quantite", "number"),
                        new ReportColumn("amount", "CA", "number")),
                rows,
                barChart(rows, "product", "amount", "CA"));
    }

    @Override
    public ReportResponse topCustomers(int limit, String from, String to) {
        validateLimit(limit);
        Range range = resolveRange(null, from, to);
        requireModel("sale.order", "Ventes (sale)");

        List<Map<String, Object>> groups = readGroup("sale.order", dateStateDomain(range),
                List.of("amount_total:sum"), List.of("partner_id"), GROUP_LIMIT, null);

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> g : groups) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", m2oId(g.get("partner_id")));
            row.put("customer", m2oLabel(g.get("partner_id")));
            row.put("order_count", toInt(g.get("__count")));
            row.put("amount", toDouble(g.get("amount_total")));
            rows.add(row);
        }
        rows.sort(Comparator.comparingDouble(r -> -toDouble(r.get("amount"))));
        rows = truncate(rows, limit);

        return new ReportResponse(
                scopedTitle("Top clients - " + range.label()),
                List.of(new ReportColumn("id", "", "hidden"),
                        new ReportColumn("customer", "Client", "string"),
                        new ReportColumn("order_count", "Commandes", "int"),
                        new ReportColumn("amount", "CA", "number")),
                rows,
                barChart(rows, "customer", "amount", "CA"));
    }

    @Override
    public ReportResponse topSellers(int limit, String from, String to) {
        validateLimit(limit);
        Range range = resolveRange(null, from, to);
        requireModel("sale.order", "Ventes (sale)");

        List<Map<String, Object>> groups = readGroup("sale.order", dateStateDomain(range),
                List.of("amount_total:sum"), List.of("user_id"), GROUP_LIMIT, null);
        List<Map<String, Object>> rows = groupRows(groups, "user_id", "seller");

        return new ReportResponse(
                scopedTitle("Ventes par commercial - " + range.label()),
                List.of(new ReportColumn("seller", "Commercial", "string"),
                        new ReportColumn("order_count", "Commandes", "int"),
                        new ReportColumn("amount", "CA", "number")),
                truncate(rows, limit),
                barChart(truncate(rows, limit), "seller", "amount", "CA"));
    }

    @Override
    public ReportResponse salesByTeam(int limit, String from, String to) {
        validateLimit(limit);
        Range range = resolveRange(null, from, to);
        requireModel("sale.order", "Ventes (sale)");

        List<Map<String, Object>> groups = readGroup("sale.order", dateStateDomain(range),
                List.of("amount_total:sum"), List.of("team_id"), GROUP_LIMIT, null);
        List<Map<String, Object>> rows = groupRows(groups, "team_id", "team");

        return new ReportResponse(
                scopedTitle("Ventes par equipe - " + range.label()),
                List.of(new ReportColumn("team", "Equipe", "string"),
                        new ReportColumn("order_count", "Commandes", "int"),
                        new ReportColumn("amount", "CA", "number")),
                truncate(rows, limit),
                barChart(truncate(rows, limit), "team", "amount", "CA"));
    }

    @Override
    public ReportResponse salesOrders(int limit, String from, String to) {
        validateLimit(limit);
        Range range = resolveRange(null, from, to);
        requireModel("sale.order", "Ventes (sale)");

        List<Map<String, Object>> orders = searchRead("sale.order", dateStateDomain(range),
                List.of("id", "name", "date_order", "partner_id", "amount_total", "state"), limit,
                "date_order desc");

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> o : orders) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", toLong(o.get("id")));
            row.put("name", o.getOrDefault("name", ""));
            row.put("date", o.getOrDefault("date_order", ""));
            row.put("customer", m2oLabel(o.get("partner_id")));
            row.put("amount", toDouble(o.get("amount_total")));
            row.put("state", o.getOrDefault("state", ""));
            rows.add(row);
        }

        return new ReportResponse(
                scopedTitle("Commandes - " + range.label()),
                List.of(new ReportColumn("id", "", "hidden"),
                        new ReportColumn("name", "Commande", "string"),
                        new ReportColumn("date", "Date", "string"),
                        new ReportColumn("customer", "Client", "string"),
                        new ReportColumn("amount", "Montant", "number"),
                        new ReportColumn("state", "Etat", "string")),
                rows,
                null);
    }

    @Override
    public ReportResponse orderLines(long orderId) {
        requireModel("sale.order.line", "Ventes (sale)");
        List<Map<String, Object>> head = searchRead("sale.order", List.of(List.<Object>of("id", "=", orderId)),
                List.of("name", "partner_id", "date_order", "amount_total"), 1, null);
        if (head.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Commande introuvable.");
        }
        String orderName = String.valueOf(head.get(0).getOrDefault("name", "#" + orderId));

        List<Map<String, Object>> lines = searchRead("sale.order.line",
                List.of(List.<Object>of("order_id", "=", orderId)),
                List.of("product_id", "name", "product_uom_qty", "price_unit", "discount", "price_subtotal"),
                MAX_LIMIT, "id asc");

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> l : lines) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("product", m2oLabel(l.get("product_id")));
            row.put("description", l.getOrDefault("name", ""));
            row.put("qty", toDouble(l.get("product_uom_qty")));
            row.put("unit_price", toDouble(l.get("price_unit")));
            row.put("discount", toDouble(l.get("discount")));
            row.put("subtotal", toDouble(l.get("price_subtotal")));
            rows.add(row);
        }

        return new ReportResponse(
                scopedTitle("Commande " + orderName + " - lignes"),
                List.of(new ReportColumn("product", "Produit", "string"),
                        new ReportColumn("description", "Description", "string"),
                        new ReportColumn("qty", "Qte", "number"),
                        new ReportColumn("unit_price", "Prix unitaire", "number"),
                        new ReportColumn("discount", "Remise %", "number"),
                        new ReportColumn("subtotal", "Sous-total", "number")),
                rows,
                null);
    }

    @Override
    public ReportResponse customerOrders(long partnerId, int limit) {
        validateLimit(limit);
        requireModel("sale.order", "Ventes (sale)");
        String customer = partnerName(partnerId);

        List<Map<String, Object>> orders = searchRead("sale.order",
                List.of(List.<Object>of("partner_id", "=", partnerId)),
                List.of("id", "name", "date_order", "amount_total", "state"), limit, "date_order desc");
        if (orders.isEmpty() && currentUserProvider.current().role() == Role.COMMERCIAL) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Aucune commande associee a ce client pour ce commercial.");
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> o : orders) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", toLong(o.get("id")));
            row.put("name", o.getOrDefault("name", ""));
            row.put("date", o.getOrDefault("date_order", ""));
            row.put("amount", toDouble(o.get("amount_total")));
            row.put("state", o.getOrDefault("state", ""));
            rows.add(row);
        }

        return new ReportResponse(
                scopedTitle("Commandes - " + customer),
                List.of(new ReportColumn("id", "", "hidden"),
                        new ReportColumn("name", "Commande", "string"),
                        new ReportColumn("date", "Date", "string"),
                        new ReportColumn("amount", "Montant", "number"),
                        new ReportColumn("state", "Etat", "string")),
                rows,
                null);
    }

    @Override
    public ReportResponse productStock(long productId) {
        requireModel("product.product", "Produits/Stock (product)");
        requireModel("stock.quant", "Stock (stock)");
        String product = productName(productId);

        List<Map<String, Object>> quants = searchRead("stock.quant",
                List.of(List.<Object>of("product_id", "=", productId)),
                List.of("location_id", "quantity", "available_quantity"), MAX_LIMIT, "location_id asc");

        List<Map<String, Object>> rows = new ArrayList<>();
        double total = 0;
        for (Map<String, Object> q : quants) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("location", m2oLabel(q.get("location_id")));
            row.put("quantity", toDouble(q.get("quantity")));
            row.put("available", toDouble(q.get("available_quantity")));
            total += toDouble(q.get("quantity"));
            rows.add(row);
        }

        return new ReportResponse(
                scopedTitle("Stock - " + product + " (total " + round2(total) + ")"),
                List.of(new ReportColumn("location", "Emplacement", "string"),
                        new ReportColumn("quantity", "Quantite", "number"),
                        new ReportColumn("available", "Disponible", "number")),
                rows,
                barChart(rows, "location", "quantity", "Quantite"));
    }

    @Override
    public ReportResponse lowStock(int limit, double threshold) {
        validateLimit(limit);
        if (threshold < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "threshold doit etre >= 0.");
        }
        requireModel("product.product", "Produits/Stock (product)");

        List<Map<String, Object>> products = new ArrayList<>(searchRead("product.product",
                List.of(List.<Object>of("is_storable", "=", true),
                        List.<Object>of("qty_available", "<=", threshold)),
                List.of("id", "default_code", "name", "qty_available", "virtual_available", "list_price"),
                MAX_LIMIT, null));
        // Odoo 19 refuse d'ordonner sur qty_available (champ calcule non stocke) : tri applicatif.
        products.sort(Comparator.comparingDouble(p -> toDouble(p.get("qty_available"))));

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> p : products) {
            if (rows.size() >= limit) {
                break;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", toLong(p.get("id")));
            row.put("default_code", p.getOrDefault("default_code", ""));
            row.put("name", p.getOrDefault("name", ""));
            row.put("qty_available", toDouble(p.get("qty_available")));
            row.put("virtual_available", toDouble(p.get("virtual_available")));
            row.put("list_price", toDouble(p.get("list_price")));
            rows.add(row);
        }

        return new ReportResponse(
                scopedTitle("Stock faible (<= " + round2(threshold) + ")"),
                List.of(new ReportColumn("id", "", "hidden"),
                        new ReportColumn("default_code", "Reference", "string"),
                        new ReportColumn("name", "Nom", "string"),
                        new ReportColumn("qty_available", "Stock", "number"),
                        new ReportColumn("virtual_available", "Previsionnel", "number"),
                        new ReportColumn("list_price", "Prix", "number")),
                rows,
                barChart(rows, "name", "qty_available", "Stock"));
    }

    @Override
    public ReportResponse crmPipeline() {
        requireModel("crm.lead", "CRM (crm)");
        List<Object> domain = List.of(List.<Object>of("type", "=", "opportunity"));
        List<Map<String, Object>> groups = readGroup("crm.lead", domain,
                List.of("expected_revenue:sum"), List.of("stage_id"), GROUP_LIMIT, null);

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> g : groups) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("stage", m2oLabel(g.get("stage_id")));
            row.put("lead_count", toInt(g.get("__count")));
            row.put("expected_revenue", toDouble(g.get("expected_revenue")));
            rows.add(row);
        }
        rows.sort(Comparator.comparingDouble(r -> -toDouble(r.get("expected_revenue"))));

        List<String> labels = new ArrayList<>();
        List<Object> data = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            labels.add(String.valueOf(row.get("stage")));
            data.add(row.get("expected_revenue"));
        }
        ChartData chart = labels.isEmpty() ? null
                : new ChartData("pie", labels, List.of(new ChartSeries("Montant", data)));

        return new ReportResponse(
                scopedTitle("Pipeline CRM"),
                List.of(new ReportColumn("stage", "Etape", "string"),
                        new ReportColumn("lead_count", "Nb", "int"),
                        new ReportColumn("expected_revenue", "Montant", "number")),
                rows,
                chart);
    }

    @Override
    public ReportResponse crmOpportunities(Long stage, Long userId, int limit) {
        validateLimit(limit);
        requireModel("crm.lead", "CRM (crm)");

        List<Object> domain = new ArrayList<>();
        domain.add(List.<Object>of("type", "=", "opportunity"));
        if (stage != null) {
            domain.add(List.<Object>of("stage_id", "=", stage));
        }
        if (userId != null) {
            domain.add(List.<Object>of("user_id", "=", userId));
        }
        List<Map<String, Object>> leads = searchRead("crm.lead", domain,
                List.of("id", "name", "stage_id", "expected_revenue", "probability", "partner_id", "user_id"),
                limit, "expected_revenue desc");

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> lead : leads) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", toLong(lead.get("id")));
            row.put("name", lead.getOrDefault("name", ""));
            row.put("stage", m2oLabel(lead.get("stage_id")));
            row.put("partner", m2oLabel(lead.get("partner_id")));
            row.put("seller", m2oLabel(lead.get("user_id")));
            row.put("expected_revenue", toDouble(lead.get("expected_revenue")));
            row.put("probability", toDouble(lead.get("probability")));
            rows.add(row);
        }

        return new ReportResponse(
                scopedTitle("Opportunites ouvertes"),
                List.of(new ReportColumn("id", "", "hidden"),
                        new ReportColumn("name", "Nom", "string"),
                        new ReportColumn("stage", "Etape", "string"),
                        new ReportColumn("partner", "Client", "string"),
                        new ReportColumn("seller", "Commercial", "string"),
                        new ReportColumn("expected_revenue", "Montant", "number"),
                        new ReportColumn("probability", "Proba %", "number")),
                rows,
                null);
    }

    @Override
    public ReportResponse crmStages() {
        requireModel("crm.stage", "CRM (crm)");
        List<Map<String, Object>> stages = searchRead("crm.stage", List.of(),
                List.of("id", "name", "sequence"), GROUP_LIMIT, "sequence asc");

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> s : stages) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", toLong(s.get("id")));
            row.put("name", s.getOrDefault("name", ""));
            rows.add(row);
        }

        return new ReportResponse(
                "Etapes CRM",
                List.of(new ReportColumn("id", "", "hidden"),
                        new ReportColumn("name", "Etape", "string")),
                rows,
                null);
    }

    @Override
    public ReportResponse crmUsers() {
        List<Map<String, Object>> users = searchRead("res.users", List.of(),
                List.of("id", "name"), GROUP_LIMIT, "name asc");

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> u : users) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", toLong(u.get("id")));
            row.put("name", u.getOrDefault("name", ""));
            rows.add(row);
        }

        return new ReportResponse(
                "Commerciaux",
                List.of(new ReportColumn("id", "", "hidden"),
                        new ReportColumn("name", "Nom", "string")),
                rows,
                null);
    }

    @Override
    public ReportResponse crmOpportunity(long leadId) {
        requireModel("crm.lead", "CRM (crm)");
        List<Map<String, Object>> leads = searchRead("crm.lead",
                List.of(List.<Object>of("id", "=", leadId)),
                List.of("name", "stage_id", "partner_id", "user_id", "team_id", "expected_revenue",
                        "probability", "type", "create_date", "date_deadline"),
                1, null);
        if (leads.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Opportunite introuvable.");
        }
        Map<String, Object> lead = leads.get(0);
        String name = String.valueOf(lead.getOrDefault("name", "#" + leadId));

        List<Map<String, Object>> rows = new ArrayList<>();
        addDetail(rows, "Nom", lead.get("name"));
        addDetail(rows, "Etape", display(lead.get("stage_id")));
        addDetail(rows, "Client", display(lead.get("partner_id")));
        addDetail(rows, "Commercial", display(lead.get("user_id")));
        addDetail(rows, "Equipe", display(lead.get("team_id")));
        addDetail(rows, "Montant previsionnel", toDouble(lead.get("expected_revenue")));
        addDetail(rows, "Probabilite (%)", toDouble(lead.get("probability")));
        addDetail(rows, "Type", lead.get("type"));
        addDetail(rows, "Date de creation", lead.get("create_date"));
        addDetail(rows, "Echeance", display(lead.get("date_deadline")));

        return new ReportResponse(
                scopedTitle("Opportunite - " + name),
                List.of(new ReportColumn("field", "Champ", "string"),
                        new ReportColumn("value", "Valeur", "string")),
                rows,
                null);
    }

    @Override
    public ReportResponse productsSearch(String q, int limit) {
        validateLimit(limit);
        if (q == null || q.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le parametre q est requis.");
        }
        requireModel("product.product", "Produits/Stock (product, stock)");

        List<Object> domain = List.of("|",
                List.<Object>of("name", "ilike", q),
                List.<Object>of("default_code", "ilike", q));
        List<Map<String, Object>> products = searchRead("product.product", domain,
                List.of("id", "default_code", "name", "qty_available", "virtual_available", "list_price"),
                limit, "name asc");

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> p : products) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", toLong(p.get("id")));
            row.put("default_code", p.getOrDefault("default_code", ""));
            row.put("name", p.getOrDefault("name", ""));
            row.put("qty_available", toDouble(p.get("qty_available")));
            row.put("virtual_available", toDouble(p.get("virtual_available")));
            row.put("list_price", toDouble(p.get("list_price")));
            rows.add(row);
        }

        return new ReportResponse(
                scopedTitle("Produits - \"" + q + "\""),
                List.of(new ReportColumn("id", "", "hidden"),
                        new ReportColumn("default_code", "Reference", "string"),
                        new ReportColumn("name", "Nom", "string"),
                        new ReportColumn("qty_available", "Stock", "number"),
                        new ReportColumn("virtual_available", "Previsionnel", "number"),
                        new ReportColumn("list_price", "Prix", "number")),
                rows,
                null);
    }

    @Override
    public ReportResponse customersAtRisk(int days, int limit) {
        validateLimit(limit);
        if (days < 1 || days > 3650) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "days doit etre comprise entre 1 et 3650.");
        }
        requireModel("sale.order", "Ventes (sale)");

        LocalDate today = LocalDate.now();
        LocalDate lastStartDate = today.minusDays(TREND_DAYS - 1);
        LocalDate prevEndDate = lastStartDate.minusDays(1);
        LocalDate prevStartDate = prevEndDate.minusDays(TREND_DAYS - 1);
        List<Object> confirmed = List.of(List.<Object>of("state", "in", SALE_STATES));

        List<Map<String, Object>> lastGroups = readGroup("sale.order", confirmed,
                List.of("amount_total:sum", "date_order:max"), List.of("partner_id"), RISK_GROUP_LIMIT, null);
        List<Map<String, Object>> firstGroups = readGroup("sale.order", confirmed,
                List.of("date_order:min"), List.of("partner_id"), RISK_GROUP_LIMIT, null);
        List<Map<String, Object>> last90Groups = readGroup("sale.order",
                List.of(List.<Object>of("state", "in", SALE_STATES),
                        List.<Object>of("date_order", ">=", fmtStart(lastStartDate)),
                        List.<Object>of("date_order", "<=", fmtEnd(today))),
                List.of("amount_total:sum"), List.of("partner_id"), RISK_GROUP_LIMIT, null);
        List<Map<String, Object>> prev90Groups = readGroup("sale.order",
                List.of(List.<Object>of("state", "in", SALE_STATES),
                        List.<Object>of("date_order", ">=", fmtStart(prevStartDate)),
                        List.<Object>of("date_order", "<=", fmtEnd(prevEndDate))),
                List.of("amount_total:sum"), List.of("partner_id"), RISK_GROUP_LIMIT, null);

        Map<Long, RiskData> data = new LinkedHashMap<>();
        for (Map<String, Object> g : lastGroups) {
            long pid = m2oId(g.get("partner_id"));
            if (pid <= 0) {
                continue;
            }
            RiskData d = new RiskData(pid, m2oLabel(g.get("partner_id")));
            d.revenue = toDouble(g.get("amount_total"));
            d.orders = toInt(g.get("__count"));
            d.lastOrder = parseOdooDateTime(g.get("date_order"));
            data.put(pid, d);
        }
        for (Map<String, Object> g : firstGroups) {
            RiskData d = data.get(m2oId(g.get("partner_id")));
            if (d != null) {
                d.firstOrder = parseOdooDateTime(g.get("date_order"));
            }
        }
        for (Map<String, Object> g : last90Groups) {
            RiskData d = data.get(m2oId(g.get("partner_id")));
            if (d != null) {
                d.last90 = toDouble(g.get("amount_total"));
            }
        }
        for (Map<String, Object> g : prev90Groups) {
            RiskData d = data.get(m2oId(g.get("partner_id")));
            if (d != null) {
                d.prev90 = toDouble(g.get("amount_total"));
            }
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        for (RiskData d : data.values()) {
            if (d.lastOrder == null) {
                continue;
            }
            long inactive = Math.max(0, ChronoUnit.DAYS.between(d.lastOrder.toLocalDate(), today));
            if (inactive <= days) {
                continue;
            }
            double trend = d.prev90 > 0 ? (d.last90 - d.prev90) / d.prev90 * 100d
                    : (d.last90 > 0 ? 100d : 0d);
            double avgInterval = 0;
            if (d.firstOrder != null && d.orders > 1) {
                long span = ChronoUnit.DAYS.between(d.firstOrder.toLocalDate(), d.lastOrder.toLocalDate());
                avgInterval = span > 0 ? (double) span / (d.orders - 1) : 0;
            }
            double inactivityScore = clamp(100d * inactive / (days * 2d), 0, 100);
            double declineScore = d.prev90 > 0 ? clamp((d.prev90 - d.last90) / d.prev90 * 100d, 0, 100) : 0;
            double frequencyScore = avgInterval > 0
                    ? clamp((inactive / avgInterval - 1d) * 100d, 0, 100)
                    : (d.orders <= 1 ? 100 : 0);
            double score = round2(inactivityScore * 0.5 + declineScore * 0.3 + frequencyScore * 0.2);
            String level = score >= 70 ? "eleve" : (score >= 40 ? "moyen" : "faible");

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", d.partnerId);
            row.put("client", d.client.isBlank() ? NO_VALUE : d.client);
            row.put("last_order", d.lastOrder.format(DATE_FMT));
            row.put("days_inactive", inactive);
            row.put("revenue", round2(d.revenue));
            row.put("trend", round2(trend));
            row.put("score", score);
            row.put("level", level);
            rows.add(row);
        }
        rows.sort(Comparator.comparingDouble(r -> -toDouble(r.get("score"))));
        rows = truncate(rows, limit);

        return new ReportResponse(
                scopedTitle("Clients a risque (> " + days + " jours)"),
                List.of(new ReportColumn("id", "", "hidden"),
                        new ReportColumn("client", "Client", "string"),
                        new ReportColumn("last_order", "Derniere commande", "string"),
                        new ReportColumn("days_inactive", "Jours d'inactivite", "int"),
                        new ReportColumn("revenue", "CA historique", "number"),
                        new ReportColumn("trend", "Tendance %", "number"),
                        new ReportColumn("score", "Score", "number"),
                        new ReportColumn("level", "Niveau", "string")),
                rows,
                barChart(rows, "client", "score", "Score de risque"));
    }

    @Override
    public ReportResponse compare(String metric, String period, String mode) {
        String m = (metric == null || metric.isBlank()) ? "sales" : metric;
        String p = (period == null || period.isBlank()) ? "month" : period;
        String md = (mode == null || mode.isBlank()) ? "previous" : mode;
        if (!COMPARE_METRICS.contains(m)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "metric doit etre sales, orders, avg_basket ou new_customers.");
        }
        if (!COMPARE_PERIODS.contains(p)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "period doit etre month, quarter ou year.");
        }
        if (!COMPARE_MODES.contains(md)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "mode doit etre previous ou last_year.");
        }

        LocalDate today = LocalDate.now();
        LocalDate curStart;
        switch (p) {
            case "quarter" -> {
                int firstMonth = ((today.getMonthValue() - 1) / 3) * 3 + 1;
                curStart = LocalDate.of(today.getYear(), firstMonth, 1);
            }
            case "year" -> curStart = today.withDayOfYear(1);
            default -> curStart = today.withDayOfMonth(1);
        }
        LocalDate curEnd = today;
        LocalDate cmpStart;
        LocalDate cmpEnd;
        if ("last_year".equals(md)) {
            cmpStart = curStart.minusYears(1);
            cmpEnd = curEnd.minusYears(1);
        } else {
            cmpStart = switch (p) {
                case "quarter" -> curStart.minusMonths(3);
                case "year" -> curStart.minusYears(1);
                default -> curStart.minusMonths(1);
            };
            cmpEnd = curStart.minusDays(1);
        }

        String gran = "month".equals(p) ? "day" : ("quarter".equals(p) ? "week" : "month");
        String field = "new_customers".equals(m) ? "create_date" : "date_order";
        String groupKey = field + ":" + gran;

        List<Map<String, Object>> curGroups;
        List<Map<String, Object>> cmpGroups;
        if ("new_customers".equals(m)) {
            curGroups = readGroup("res.partner", rangeDomain("create_date", curStart, curEnd),
                    List.of("id:count"), List.of(groupKey), COMPARE_GROUP_LIMIT, "create_date asc");
            cmpGroups = readGroup("res.partner", rangeDomain("create_date", cmpStart, cmpEnd),
                    List.of("id:count"), List.of(groupKey), COMPARE_GROUP_LIMIT, "create_date asc");
        } else {
            requireModel("sale.order", "Ventes (sale)");
            List<Object> curDomain = new ArrayList<>();
            curDomain.add(List.<Object>of("state", "in", SALE_STATES));
            curDomain.addAll(rangeDomain("date_order", curStart, curEnd));
            List<Object> cmpDomain = new ArrayList<>();
            cmpDomain.add(List.<Object>of("state", "in", SALE_STATES));
            cmpDomain.addAll(rangeDomain("date_order", cmpStart, cmpEnd));
            curGroups = readGroup("sale.order", curDomain,
                    List.of("amount_total:sum"), List.of(groupKey), COMPARE_GROUP_LIMIT, "date_order asc");
            cmpGroups = readGroup("sale.order", cmpDomain,
                    List.of("amount_total:sum"), List.of(groupKey), COMPARE_GROUP_LIMIT, "date_order asc");
        }

        double[] curValues = bucketValues(curGroups, m);
        double[] cmpValues = bucketValues(cmpGroups, m);
        List<String> labels = new ArrayList<>();
        List<Object> curData = new ArrayList<>();
        List<Object> cmpData = new ArrayList<>();
        for (int i = 0; i < curGroups.size(); i++) {
            labels.add(String.valueOf(groupValue(curGroups.get(i), groupKey, field)));
            curData.add(round2(curValues[i]));
            cmpData.add(i < cmpValues.length ? round2(cmpValues[i]) : 0d);
        }
        ChartData chart = labels.isEmpty() ? null
                : new ChartData("line", labels, List.of(
                        new ChartSeries("Courante", curData),
                        new ChartSeries("Comparaison", cmpData)));

        double curTotal = round2(metricTotal(curGroups, m));
        double cmpTotal = round2(metricTotal(cmpGroups, m));
        double difference = round2(curTotal - cmpTotal);
        double differencePct = cmpTotal != 0
                ? round2((curTotal - cmpTotal) / cmpTotal * 100d)
                : (curTotal > 0 ? 100d : 0d);
        String trend = Math.abs(differencePct) < 1d ? "stable" : (difference > 0 ? "hausse" : "baisse");

        List<Map<String, Object>> rows = new ArrayList<>();
        rows.add(kpi("Periode courante", curTotal));
        rows.add(kpi("Periode de comparaison", cmpTotal));
        rows.add(kpi("Difference", difference));
        rows.add(kpi("Difference (%)", differencePct + " %"));
        rows.add(kpi("Tendance", trend));

        return new ReportResponse(
                scopedTitle("Comparaison - " + compareMetricLabel(m) + " (" + comparePeriodLabel(p)
                        + ", " + compareModeLabel(md) + ")"),
                List.of(new ReportColumn("metric", "Indicateur", "string"),
                        new ReportColumn("value", "Valeur", "string")),
                rows,
                chart);
    }

    private static List<Object> rangeDomain(String field, LocalDate start, LocalDate end) {
        return List.of(
                List.<Object>of(field, ">=", fmtStart(start)),
                List.<Object>of(field, "<=", fmtEnd(end)));
    }

    private static double[] bucketValues(List<Map<String, Object>> groups, String metric) {
        double[] values = new double[groups.size()];
        for (int i = 0; i < groups.size(); i++) {
            Map<String, Object> g = groups.get(i);
            double sum = toDouble(g.get("amount_total"));
            int count = toInt(g.get("__count"));
            values[i] = switch (metric) {
                case "orders", "new_customers" -> count;
                case "avg_basket" -> count > 0 ? sum / count : 0d;
                default -> sum;
            };
        }
        return values;
    }

    private static double metricTotal(List<Map<String, Object>> groups, String metric) {
        double sum = 0;
        int count = 0;
        for (Map<String, Object> g : groups) {
            sum += toDouble(g.get("amount_total"));
            count += toInt(g.get("__count"));
        }
        return switch (metric) {
            case "orders", "new_customers" -> count;
            case "avg_basket" -> count > 0 ? sum / count : 0d;
            default -> sum;
        };
    }

    private static String compareMetricLabel(String metric) {
        return switch (metric) {
            case "orders" -> "Commandes";
            case "avg_basket" -> "Panier moyen";
            case "new_customers" -> "Nouveaux clients";
            default -> "Chiffre d'affaires";
        };
    }

    private static String comparePeriodLabel(String period) {
        return switch (period) {
            case "quarter" -> "trimestre";
            case "year" -> "annee";
            default -> "mois";
        };
    }

    private static String compareModeLabel(String mode) {
        return "last_year".equals(mode) ? "annee precedente" : "periode precedente";
    }

    @Override
    public ReportResponse dormantOpportunities(int days, int limit) {
        if (days < 1 || days > 3650) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "days doit etre compris entre 1 et 3650.");
        }
        validateLimit(limit);
        requireModel("crm.lead", "CRM");

        LocalDate today = LocalDate.now();
        String cutoff = fmtStart(today.minusDays(days));
        List<Object> domain = List.of(
                List.<Object>of("type", "=", "opportunity"),
                List.<Object>of("date_last_stage_update", "<=", cutoff));
        List<Map<String, Object>> leads = searchRead("crm.lead", domain,
                List.of("id", "name", "stage_id", "partner_id", "user_id",
                        "expected_revenue", "probability", "date_last_stage_update"),
                limit, "date_last_stage_update asc");

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> lead : leads) {
            LocalDateTime last = parseOdooDateTime(lead.get("date_last_stage_update"));
            long inactive = last == null ? days : Math.max(0,
                    ChronoUnit.DAYS.between(last.toLocalDate(), today));
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", toLong(lead.get("id")));
            row.put("name", display(lead.get("name")));
            row.put("stage", m2oLabel(lead.get("stage_id")));
            row.put("partner", m2oLabel(lead.get("partner_id")));
            row.put("seller", m2oLabel(lead.get("user_id")));
            row.put("revenue", round2(toDouble(lead.get("expected_revenue"))));
            row.put("last_activity", last == null ? "" : last.format(DAY_FMT));
            row.put("days_inactive", inactive);
            rows.add(row);
        }

        return new ReportResponse(
                scopedTitle("Opportunites dormantes (> " + days + " jours)"),
                List.of(new ReportColumn("id", "ID", "hidden"),
                        new ReportColumn("name", "Opportunite", "string"),
                        new ReportColumn("stage", "Etape", "string"),
                        new ReportColumn("partner", "Client", "string"),
                        new ReportColumn("seller", "Commercial", "string"),
                        new ReportColumn("revenue", "CA attendu", "number"),
                        new ReportColumn("last_activity", "Derniere activite", "string"),
                        new ReportColumn("days_inactive", "Jours d'inactivite", "number")),
                rows,
                barChart(rows, "name", "days_inactive", "Jours d'inactivite"));
    }

    @Override
    public ReportResponse lateDeliveries(int limit) {
        validateLimit(limit);
        requireModel("sale.order", "Ventes (sale)");

        LocalDate today = LocalDate.now();
        List<Object> domain = List.of(
                List.<Object>of("state", "=", "sale"),
                List.<Object>of("commitment_date", "!=", false),
                List.<Object>of("commitment_date", "<", fmtStart(today)));
        List<Map<String, Object>> orders = searchRead("sale.order", domain,
                List.of("id", "name", "partner_id", "commitment_date", "amount_total"),
                limit, "commitment_date asc");

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> order : orders) {
            LocalDateTime commitment = parseOdooDateTime(order.get("commitment_date"));
            long late = commitment == null ? 0
                    : Math.max(0, ChronoUnit.DAYS.between(commitment.toLocalDate(), today));
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", toLong(order.get("id")));
            row.put("name", display(order.get("name")));
            row.put("partner", m2oLabel(order.get("partner_id")));
            row.put("expected_date", commitment == null ? "" : commitment.format(DAY_FMT));
            row.put("days_late", late);
            row.put("amount", round2(toDouble(order.get("amount_total"))));
            rows.add(row);
        }

        return new ReportResponse(
                scopedTitle("Commandes en retard de livraison"),
                List.of(new ReportColumn("id", "ID", "hidden"),
                        new ReportColumn("name", "Commande", "string"),
                        new ReportColumn("partner", "Client", "string"),
                        new ReportColumn("expected_date", "Livraison prevue", "string"),
                        new ReportColumn("days_late", "Jours de retard", "number"),
                        new ReportColumn("amount", "Montant", "number")),
                rows,
                barChart(rows, "name", "days_late", "Jours de retard"));
    }

    private void validateLimit(int limit) {
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "limit doit etre comprise entre 1 et " + MAX_LIMIT + ".");
        }
    }

    private List<Map<String, Object>> groupRows(List<Map<String, Object>> groups, String groupKey, String outputKey) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> g : groups) {
            Map<String, Object> row = new LinkedHashMap<>();
            String label = m2oLabel(g.get(groupKey));
            row.put(outputKey, label.isBlank() ? NO_VALUE : label);
            row.put("order_count", toInt(g.get("__count")));
            row.put("amount", toDouble(g.get("amount_total")));
            rows.add(row);
        }
        rows.sort(Comparator.comparingDouble(r -> -toDouble(r.get("amount"))));
        return rows;
    }

    private String partnerName(long partnerId) {
        List<Map<String, Object>> partners = searchRead("res.partner",
                List.of(List.<Object>of("id", "=", partnerId)),
                List.of("name"), 1, null);
        return partners.isEmpty() ? ("#" + partnerId) : String.valueOf(partners.get(0).get("name"));
    }

    private String productName(long productId) {
        List<Map<String, Object>> products = searchRead("product.product",
                List.of(List.<Object>of("id", "=", productId)),
                List.of("name", "default_code"), 1, null);
        if (products.isEmpty()) {
            return "#" + productId;
        }
        Map<String, Object> p = products.get(0);
        String code = String.valueOf(p.getOrDefault("default_code", ""));
        String name = String.valueOf(p.getOrDefault("name", ""));
        return code.isBlank() || "false".equals(code) ? name : "[" + code + "] " + name;
    }

    private Range resolveRange(String period, String from, String to) {
        LocalDate f = parseDate(from, "from");
        LocalDate t = parseDate(to, "to");
        if ((f == null) != (t == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Les parametres from et to doivent etre fournis ensemble.");
        }
        if (period != null && !period.isBlank() && !PERIODS.contains(period)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "period doit etre week, month ou year.");
        }

        LocalDate now = LocalDate.now();
        LocalDate start;
        LocalDate end;
        String granularity;
        if (f != null) {
            start = f;
            end = t;
            if (start.isAfter(end)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "from doit etre <= to.");
            }
            granularity = (period != null && !period.isBlank()) ? period : "month";
        } else {
            String p = (period == null || period.isBlank()) ? "month" : period;
            end = now;
            switch (p) {
                case "week" -> start = now.with(DayOfWeek.MONDAY);
                case "year" -> start = now.withDayOfYear(1);
                default -> start = now.withDayOfMonth(1);
            }
            granularity = p;
        }
        return new Range(start, end, fmtStart(start), fmtEnd(end), granularity, start + " -> " + end);
    }

    private Range previousRange(Range range) {
        long days = ChronoUnit.DAYS.between(range.start(), range.end()) + 1;
        LocalDate prevEnd = range.start().minusDays(1);
        LocalDate prevStart = prevEnd.minusDays(days - 1);
        return new Range(prevStart, prevEnd, fmtStart(prevStart), fmtEnd(prevEnd),
                range.granularity(), prevStart + " -> " + prevEnd);
    }

    private LocalDate parseDate(String value, String name) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Parametre " + name + " invalide (format attendu yyyy-MM-dd).");
        }
    }

    private void requireModel(String model, String module) {
        if (!odooJson2Client.modelExists(model)) {
            throw new OdooModelNotFoundException(
                    "Le module \"" + module + "\" n'est pas installe sur cette instance Odoo (modele "
                            + model + " absent).");
        }
    }

    private List<Object> dateStateDomain(Range range) {
        return List.of(
                List.<Object>of("state", "in", SALE_STATES),
                List.<Object>of("date_order", ">=", range.from()),
                List.<Object>of("date_order", "<=", range.to()));
    }

    private List<Object> dateDomain(String field, Range range) {
        return List.of(
                List.<Object>of(field, ">=", range.from()),
                List.<Object>of(field, "<=", range.to()));
    }

    private List<Map<String, Object>> readGroup(String model, List<?> domain, List<String> fields,
                                                List<String> groupby, int limit, String orderby) {
        if (commercialScopeMissing()) {
            return List.of();
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("domain", scopedDomain(model, domain));
        body.put("fields", fields);
        body.put("groupby", groupby);
        body.put("lazy", false);
        body.put("limit", limit);
        if (orderby != null) {
            body.put("orderby", orderby);
        }
        return asListOfMaps(odooJson2Client.call(model, "read_group", body));
    }

    private List<Map<String, Object>> searchRead(String model, List<?> domain, List<String> fields,
                                                 int limit, String order) {
        if (commercialScopeMissing()) {
            return List.of();
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("domain", scopedDomain(model, domain));
        body.put("fields", fields);
        body.put("limit", limit);
        if (order != null) {
            body.put("order", order);
        }
        return asListOfMaps(odooJson2Client.call(model, "search_read", body));
    }

    private int searchCount(String model, List<?> domain) {
        if (commercialScopeMissing()) {
            return 0;
        }
        Object raw = odooJson2Client.call(model, "search_count",
                Map.of("domain", scopedDomain(model, domain)));
        return raw instanceof Number n ? n.intValue() : 0;
    }

    private List<Object> scopedDomain(String model, List<?> domain) {
        CurrentUser user = currentUserProvider.current();
        if (user.role() != Role.COMMERCIAL) {
            return new ArrayList<>(domain);
        }
        String field = switch (model) {
            case "sale.order" -> "user_id";
            case "sale.order.line" -> "order_id.user_id";
            case "crm.lead" -> "user_id";
            default -> null;
        };
        if (field == null) {
            return new ArrayList<>(domain);
        }
        List<Object> scoped = new ArrayList<>(domain);
        scoped.add(List.<Object>of(field, "=", user.odooUserId()));
        return scoped;
    }

    private boolean commercialScopeMissing() {
        CurrentUser user = currentUserProvider.current();
        return user.role() == Role.COMMERCIAL && user.odooUserId() == null;
    }

    private String scopedTitle(String title) {
        return commercialScopeMissing()
                ? title + " - Compte Odoo non lie : aucune donnee disponible"
                : title;
    }

    private Map<String, Object> kpi(String metric, Object value) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("metric", metric);
        row.put("value", value);
        return row;
    }

    private void addDetail(List<Map<String, Object>> rows, String field, Object value) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("field", field);
        row.put("value", display(value));
        rows.add(row);
    }

    private ChartData barChart(List<Map<String, Object>> rows, String labelKey, String valueKey, String seriesName) {
        if (rows.isEmpty()) {
            return null;
        }
        List<String> labels = new ArrayList<>();
        List<Object> data = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            labels.add(String.valueOf(row.get(labelKey)));
            data.add(row.get(valueKey));
        }
        return new ChartData("bar", labels, List.of(new ChartSeries(seriesName, data)));
    }

    private List<Map<String, Object>> truncate(List<Map<String, Object>> rows, int limit) {
        if (rows.size() <= limit) {
            return rows;
        }
        return new ArrayList<>(rows.subList(0, limit));
    }

    private static Object groupValue(Map<String, Object> group, String primary, String fallback) {
        Object value = group.get(primary);
        if (value == null) {
            value = group.get(fallback);
        }
        return value == null ? "" : value;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> asListOfMaps(Object raw) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (raw instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> map) {
                    out.add((Map<String, Object>) map);
                }
            }
        }
        return out;
    }

    private static Object display(Object value) {
        if (value instanceof List<?> list) {
            return list.size() >= 2 && list.get(1) != null ? list.get(1) : "";
        }
        if (value instanceof Boolean b) {
            return b ? "Oui" : "Non";
        }
        return value == null ? "" : value;
    }

    private static double toDouble(Object value) {
        return value instanceof Number n ? n.doubleValue() : 0d;
    }

    private static int toInt(Object value) {
        return value instanceof Number n ? n.intValue() : 0;
    }

    private static long toLong(Object value) {
        return value instanceof Number n ? n.longValue() : 0L;
    }

    private static double round2(double value) {
        return Math.round(value * 100d) / 100d;
    }

    private static long m2oId(Object value) {
        if (value instanceof List<?> list && !list.isEmpty() && list.get(0) instanceof Number n) {
            return n.longValue();
        }
        if (value instanceof Number n) {
            return n.longValue();
        }
        return 0L;
    }

    private static String m2oLabel(Object value) {
        if (value instanceof List<?> list && list.size() >= 2 && list.get(1) != null) {
            return String.valueOf(list.get(1));
        }
        if (value instanceof String s) {
            return s;
        }
        return "";
    }

    private static String fmtStart(LocalDate date) {
        return date.atStartOfDay().format(DATE_FMT);
    }

    private static String fmtEnd(LocalDate date) {
        return date.atTime(23, 59, 59).format(DATE_FMT);
    }

    private static LocalDateTime parseOdooDateTime(Object value) {
        if (value instanceof String s && !s.isBlank()) {
            try {
                return LocalDateTime.parse(s.trim().replace(' ', 'T'));
            } catch (DateTimeParseException ignored) {
                return null;
            }
        }
        return null;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static final class RiskData {
        private final long partnerId;
        private final String client;
        private LocalDateTime firstOrder;
        private LocalDateTime lastOrder;
        private double revenue;
        private int orders;
        private double last90;
        private double prev90;

        private RiskData(long partnerId, String client) {
            this.partnerId = partnerId;
            this.client = client;
        }
    }

    private record Range(LocalDate start, LocalDate end, String from, String to,
                         String granularity, String label) {
    }
}
