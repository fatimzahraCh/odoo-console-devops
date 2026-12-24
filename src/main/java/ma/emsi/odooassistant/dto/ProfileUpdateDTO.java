package ma.emsi.odooassistant.dto;

import jakarta.validation.constraints.NotBlank;

public record ProfileUpdateDTO(@NotBlank String nom) {
}
