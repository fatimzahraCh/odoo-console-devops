package ma.emsi.odooassistant.dto.admin;

import ma.emsi.odooassistant.entity.Role;

public record AdminUserDTO(Long id, String nom, String email, Role role, Long odooUserId) {
}
