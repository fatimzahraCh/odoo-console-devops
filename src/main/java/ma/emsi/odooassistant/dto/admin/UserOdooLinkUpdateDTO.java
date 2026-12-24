package ma.emsi.odooassistant.dto.admin;

import jakarta.validation.constraints.Positive;

public record UserOdooLinkUpdateDTO(@Positive Long odooUserId) {
}
