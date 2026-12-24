package ma.emsi.odooassistant.service;

import ma.emsi.odooassistant.dto.report.ReportResponse;

public interface OdooQueryService {

    ReportResponse dashboard(String period, String from, String to);

    ReportResponse salesReport(String period, String from, String to);

    ReportResponse topProducts(int limit, String from, String to);

    ReportResponse topCustomers(int limit, String from, String to);

    ReportResponse topSellers(int limit, String from, String to);

    ReportResponse salesByTeam(int limit, String from, String to);

    ReportResponse salesOrders(int limit, String from, String to);

    ReportResponse orderLines(long orderId);

    ReportResponse customerOrders(long partnerId, int limit);

    ReportResponse productStock(long productId);

    ReportResponse lowStock(int limit, double threshold);

    ReportResponse crmPipeline();

    ReportResponse crmOpportunities(Long stage, Long userId, int limit);

    ReportResponse crmStages();

    ReportResponse crmUsers();

    ReportResponse crmOpportunity(long leadId);

    ReportResponse productsSearch(String q, int limit);

    ReportResponse customersAtRisk(int days, int limit);

    ReportResponse compare(String metric, String period, String mode);

    ReportResponse dormantOpportunities(int days, int limit);

    ReportResponse lateDeliveries(int limit);
}
