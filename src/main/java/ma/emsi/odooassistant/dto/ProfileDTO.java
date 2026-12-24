package ma.emsi.odooassistant.dto;

import ma.emsi.odooassistant.entity.Role;

public record ProfileDTO(String nom, String email, Role role, Long odooUserId) {
}
