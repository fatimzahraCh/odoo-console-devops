package ma.emsi.odooassistant.dto;

import ma.emsi.odooassistant.entity.Role;

public record UserDTO(Long id, String nom, String email, Role role, Long odooUserId) {
}
