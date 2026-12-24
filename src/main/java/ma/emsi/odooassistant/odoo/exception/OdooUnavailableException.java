package ma.emsi.odooassistant.odoo.exception;

import org.springframework.http.HttpStatus;

public class OdooUnavailableException extends OdooException {

    public OdooUnavailableException(String message) {
        super(HttpStatus.SERVICE_UNAVAILABLE, message);
    }

    public OdooUnavailableException(String message, Throwable cause) {
        super(HttpStatus.SERVICE_UNAVAILABLE, message, cause);
    }
}
