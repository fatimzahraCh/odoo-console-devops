package ma.emsi.odooassistant.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

import ma.emsi.odooassistant.dto.report.ReportResponse;
import ma.emsi.odooassistant.service.OdooQueryService;
import ma.emsi.odooassistant.security.AuthorizationRules;

@RestController
@RequestMapping("/api/odoo")
public class OdooController {

    private final OdooQueryService odooQueryService;

    public OdooController(OdooQueryService odooQueryService) {
        this.odooQueryService = odooQueryService;
    }

    @GetMapping("/dashboard")
    @PreAuthorize(AuthorizationRules.REPORT_READER)
    public ReportResponse dashboard(@RequestParam(required = false) String period,
                                    @RequestParam(required = false) String from,
                                    @RequestParam(required = false) String to) {
        return odooQueryService.dashboard(period, from, to);
    }

    @GetMapping("/sales/report")
    @PreAuthorize(AuthorizationRules.REPORT_READER)
    public ReportResponse salesReport(@RequestParam(required = false) String period,
                                      @RequestParam(required = false) String from,
                                      @RequestParam(required = false) String to) {
        return odooQueryService.salesReport(period, from, to);
    }

    @GetMapping("/sales/top-products")
    @PreAuthorize(AuthorizationRules.REPORT_READER)
    public ReportResponse topProducts(@RequestParam(defaultValue = "20") int limit,
                                      @RequestParam(required = false) String from,
                                      @RequestParam(required = false) String to) {
        return odooQueryService.topProducts(limit, from, to);
    }

    @GetMapping("/sales/top-customers")
    @PreAuthorize(AuthorizationRules.REPORT_READER)
    public ReportResponse topCustomers(@RequestParam(defaultValue = "20") int limit,
                                       @RequestParam(required = false) String from,
                                       @RequestParam(required = false) String to) {
        return odooQueryService.topCustomers(limit, from, to);
    }

    @GetMapping("/sales/top-sellers")
    @PreAuthorize(AuthorizationRules.NO_COMMERCIAL_GLOBAL_RANKINGS)
    public ReportResponse topSellers(@RequestParam(defaultValue = "20") int limit,
                                     @RequestParam(required = false) String from,
                                     @RequestParam(required = false) String to) {
        return odooQueryService.topSellers(limit, from, to);
    }

    @GetMapping("/sales/by-team")
    @PreAuthorize(AuthorizationRules.NO_COMMERCIAL_GLOBAL_RANKINGS)
    public ReportResponse salesByTeam(@RequestParam(defaultValue = "20") int limit,
                                      @RequestParam(required = false) String from,
                                      @RequestParam(required = false) String to) {
        return odooQueryService.salesByTeam(limit, from, to);
    }

    @GetMapping("/sales/orders")
    @PreAuthorize(AuthorizationRules.REPORT_READER)
    public ReportResponse salesOrders(@RequestParam(defaultValue = "20") int limit,
                                      @RequestParam(required = false) String from,
                                      @RequestParam(required = false) String to) {
        return odooQueryService.salesOrders(limit, from, to);
    }

    @GetMapping("/sales/orders/{id}/lines")
    @PreAuthorize(AuthorizationRules.REPORT_READER)
    public ReportResponse orderLines(@PathVariable long id) {
        return odooQueryService.orderLines(id);
    }

    @GetMapping("/sales/customers/{id}/orders")
    @PreAuthorize(AuthorizationRules.REPORT_READER)
    public ReportResponse customerOrders(@PathVariable long id,
                                         @RequestParam(defaultValue = "20") int limit) {
        return odooQueryService.customerOrders(id, limit);
    }

    @GetMapping("/products/search")
    @PreAuthorize(AuthorizationRules.REPORT_READER)
    public ReportResponse productsSearch(@RequestParam(required = false) String q,
                                         @RequestParam(defaultValue = "20") int limit) {
        return odooQueryService.productsSearch(q, limit);
    }

    @GetMapping("/products/low-stock")
    @PreAuthorize(AuthorizationRules.REPORT_READER)
    public ReportResponse lowStock(@RequestParam(defaultValue = "5") int limit,
                                   @RequestParam(defaultValue = "5") double threshold) {
        return odooQueryService.lowStock(limit, threshold);
    }

    @GetMapping("/products/{id}/stock")
    @PreAuthorize(AuthorizationRules.REPORT_READER)
    public ReportResponse productStock(@PathVariable long id) {
        return odooQueryService.productStock(id);
    }

    @GetMapping("/crm/pipeline")
    @PreAuthorize(AuthorizationRules.REPORT_READER)
    public ReportResponse crmPipeline() {
        return odooQueryService.crmPipeline();
    }

    @GetMapping("/crm/stages")
    @PreAuthorize(AuthorizationRules.REPORT_READER)
    public ReportResponse crmStages() {
        return odooQueryService.crmStages();
    }

    @GetMapping("/crm/users")
    @PreAuthorize(AuthorizationRules.ADMIN)
    public ReportResponse crmUsers() {
        return odooQueryService.crmUsers();
    }

    @GetMapping("/crm/opportunities")
    @PreAuthorize(AuthorizationRules.REPORT_READER)
    public ReportResponse crmOpportunities(@RequestParam(required = false) Long stage,
                                           @RequestParam(required = false) Long user,
                                           @RequestParam(defaultValue = "20") int limit) {
        return odooQueryService.crmOpportunities(stage, user, limit);
    }

    @GetMapping("/crm/opportunities/{id}")
    @PreAuthorize(AuthorizationRules.REPORT_READER)
    public ReportResponse crmOpportunity(@PathVariable long id) {
        return odooQueryService.crmOpportunity(id);
    }

    @GetMapping("/customers/at-risk")
    @PreAuthorize(AuthorizationRules.REPORT_READER)
    public ReportResponse customersAtRisk(@RequestParam(defaultValue = "90") int days,
                                          @RequestParam(defaultValue = "20") int limit) {
        return odooQueryService.customersAtRisk(days, limit);
    }

    @GetMapping("/compare")
    @PreAuthorize(AuthorizationRules.REPORT_READER)
    public ReportResponse compare(@RequestParam(defaultValue = "sales") String metric,
                                  @RequestParam(defaultValue = "month") String period,
                                  @RequestParam(defaultValue = "previous") String mode) {
        return odooQueryService.compare(metric, period, mode);
    }

    @GetMapping("/opportunities/dormant")
    @PreAuthorize(AuthorizationRules.ADMIN)
    public ReportResponse dormantOpportunities(@RequestParam(defaultValue = "30") int days,
                                               @RequestParam(defaultValue = "20") int limit) {
        return odooQueryService.dormantOpportunities(days, limit);
    }

    @GetMapping("/deliveries/late")
    @PreAuthorize(AuthorizationRules.ADMIN)
    public ReportResponse lateDeliveries(@RequestParam(defaultValue = "20") int limit) {
        return odooQueryService.lateDeliveries(limit);
    }
}
