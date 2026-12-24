package ma.emsi.odooassistant.odoo.exception;

import org.springframework.http.HttpStatus;

public class OdooModelNotFoundException extends OdooException {

    public OdooModelNotFoundException(String message) {
        super(HttpStatus.FAILED_DEPENDENCY, message);
    }
}
