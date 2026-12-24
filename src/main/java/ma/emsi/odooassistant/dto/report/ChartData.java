package ma.emsi.odooassistant.dto.report;

import java.util.List;

public record ChartData(String type, List<String> labels, List<ChartSeries> series) {
}
