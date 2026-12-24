package ma.emsi.odooassistant.dto.alert;

import java.time.LocalDateTime;

public record AlertDto(
        Long id,
        String type,
        String severity,
        String title,
        String message,
        int value,
        LocalDateTime createdAt,
        boolean acknowledged) {
}
