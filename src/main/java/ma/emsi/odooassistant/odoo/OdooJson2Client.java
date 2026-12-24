package ma.emsi.odooassistant.odoo;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import ma.emsi.odooassistant.odoo.exception.OdooAuthException;
import ma.emsi.odooassistant.odoo.exception.OdooBadRequestException;
import ma.emsi.odooassistant.odoo.exception.OdooModelNotFoundException;
import ma.emsi.odooassistant.odoo.exception.OdooUnavailableException;

@Component
public class OdooJson2Client {

    private static final Set<String> READ_METHODS = Set.of("search_read", "read_group", "search_count", "fields_get");
    private static final MediaType JSON_UTF8 = new MediaType(MediaType.APPLICATION_JSON, StandardCharsets.UTF_8);

    private final RestClient restClient;
    private final String database;
    private final String apiKey;
    private final ObjectMapper objectMapper;

    @Autowired
    public OdooJson2Client(
            @Value("${odoo.base-url}") String baseUrl,
            @Value("${odoo.database}") String database,
            @Value("${odoo.api-key:}") String apiKey,
            @Value("${odoo.connect-timeout-ms:5000}") long connectTimeoutMs,
            @Value("${odoo.read-timeout-ms:15000}") long readTimeoutMs,
            ObjectMapper objectMapper) {
        this(buildRestClient(baseUrl, connectTimeoutMs, readTimeoutMs), database, apiKey, objectMapper);
    }

    public OdooJson2Client(RestClient restClient, String database, String apiKey) {
        this(restClient, database, apiKey, JsonMapper.builder().build());
    }

    public OdooJson2Client(RestClient restClient, String database, String apiKey, ObjectMapper objectMapper) {
        this.restClient = restClient;
        this.database = database;
        this.apiKey = apiKey;
        this.objectMapper = objectMapper;
    }

    private static RestClient buildRestClient(String baseUrl, long connectTimeoutMs, long readTimeoutMs) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }

    public Object call(String model, String method, Map<String, Object> body) {
        if (!READ_METHODS.contains(method)) {
            throw new IllegalArgumentException("Methode Odoo non autorisee: " + method);
        }
        byte[] payload;
        try {
            payload = objectMapper.writeValueAsBytes(body == null ? Map.of() : body);
        } catch (JacksonException e) {
            throw new OdooUnavailableException("Corps de requete Odoo non serialisable.", e);
        }
        try {
            return restClient.post()
                    .uri("/json/2/{model}/{method}", model, method)
                    .contentType(JSON_UTF8)
                    .header("Authorization", "Bearer " + apiKey)
                    .header("X-Odoo-Database", database)
                    .body(payload)
                    .retrieve()
                    .body(Object.class);
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            String payloadText = safeBody(e);
            if (status == 401 || status == 403) {
                throw new OdooAuthException(
                        "Authentification Odoo refusee (cle API invalide ou droits insuffisants).", e);
            }
            if (status == 404 && payloadText.contains("does not exist")) {
                throw new OdooModelNotFoundException(
                        "Modele Odoo indisponible (module non installe) : " + model);
            }
            if (status >= 500) {
                throw new OdooUnavailableException("Odoo a renvoye une erreur serveur (" + status + ").", e);
            }
            throw new OdooBadRequestException("Requete Odoo invalide (" + status + ").", e);
        } catch (ResourceAccessException e) {
            throw new OdooUnavailableException("Odoo est injoignable ou a expire (timeout).", e);
        } catch (RestClientException e) {
            throw new OdooUnavailableException("Reponse Odoo illisible.", e);
        }
    }

    public boolean modelExists(String model) {
        try {
            call(model, "search_count", Map.of("domain", List.of()));
            return true;
        } catch (OdooModelNotFoundException e) {
            return false;
        }
    }

    private static String safeBody(RestClientResponseException e) {
        try {
            return e.getResponseBodyAsString();
        } catch (Exception ignored) {
            return "";
        }
    }
}
