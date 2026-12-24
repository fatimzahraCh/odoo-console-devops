package ma.emsi.odooassistant.dto.report;

import java.util.List;
import java.util.Map;

public record ReportResponse(
        String title,
        List<ReportColumn> columns,
        List<Map<String, Object>> rows,
        ChartData chart) {
}
