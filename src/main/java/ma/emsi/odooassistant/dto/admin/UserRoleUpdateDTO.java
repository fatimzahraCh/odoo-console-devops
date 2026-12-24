package ma.emsi.odooassistant.dto.admin;

import jakarta.validation.constraints.NotNull;
import ma.emsi.odooassistant.entity.Role;

public record UserRoleUpdateDTO(@NotNull Role role) {
}
