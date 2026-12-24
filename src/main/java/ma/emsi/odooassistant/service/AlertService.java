package ma.emsi.odooassistant.service;

import java.util.List;

import ma.emsi.odooassistant.dto.alert.AlertDto;

public interface AlertService {

    List<AlertDto> list(boolean onlyUnacknowledged);

    long unreadCount();

    AlertDto acknowledge(Long id);

    int evaluate();
}
