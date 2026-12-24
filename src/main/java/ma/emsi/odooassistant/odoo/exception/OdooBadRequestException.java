package ma.emsi.odooassistant.odoo.exception;

import org.springframework.http.HttpStatus;

public class OdooBadRequestException extends OdooException {

    public OdooBadRequestException(String message) {
        super(HttpStatus.BAD_GATEWAY, message);
    }

    public OdooBadRequestException(String message, Throwable cause) {
        super(HttpStatus.BAD_GATEWAY, message, cause);
    }
}
