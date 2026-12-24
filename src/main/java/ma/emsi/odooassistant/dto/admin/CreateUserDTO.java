package ma.emsi.odooassistant.dto.admin;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import ma.emsi.odooassistant.entity.Role;

public record CreateUserDTO(
        @NotBlank String nom,
        @Email @NotBlank String email,
        @NotBlank @Size(min = 8) String motDePasse,
        Role role) {
}