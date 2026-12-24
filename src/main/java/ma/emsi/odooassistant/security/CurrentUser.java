package ma.emsi.odooassistant.security;

import ma.emsi.odooassistant.entity.Role;

public record CurrentUser(Long id, Role role, Long odooUserId) {
}
