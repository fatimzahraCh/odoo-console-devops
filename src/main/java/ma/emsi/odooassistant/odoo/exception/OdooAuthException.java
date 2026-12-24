package ma.emsi.odooassistant.odoo.exception;

import org.springframework.http.HttpStatus;

public class OdooAuthException extends OdooException {

    public OdooAuthException(String message) {
        super(HttpStatus.BAD_GATEWAY, message);
    }

    public OdooAuthException(String message, Throwable cause) {
        super(HttpStatus.BAD_GATEWAY, message, cause);
    }
}
