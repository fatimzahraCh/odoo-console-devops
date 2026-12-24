package ma.emsi.odooassistant.security;

public final class AuthorizationRules {

    public static final String ADMIN = "hasRole('ADMIN')";
    public static final String REPORT_READER = "hasAnyRole('ADMIN', 'COMMERCIAL')";
    public static final String NO_COMMERCIAL_GLOBAL_RANKINGS =
            "hasAnyRole('ADMIN')";

    private AuthorizationRules() {
    }
}
