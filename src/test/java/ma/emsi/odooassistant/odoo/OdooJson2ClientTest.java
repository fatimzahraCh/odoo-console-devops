package ma.emsi.odooassistant.odoo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import ma.emsi.odooassistant.odoo.exception.OdooAuthException;
import ma.emsi.odooassistant.odoo.exception.OdooModelNotFoundException;
import ma.emsi.odooassistant.odoo.exception.OdooUnavailableException;

class OdooJson2ClientTest {

    private MockRestServiceServer server;
    private OdooJson2Client client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://odoo.test");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new OdooJson2Client(builder.build(), "odoo_pfa", "test-key");
    }

    @Test
    void searchReadSendsHeadersAndParsesList() {
        server.expect(requestTo("http://odoo.test/json/2/res.partner/search_read"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer test-key"))
                .andExpect(header("X-Odoo-Database", "odoo_pfa"))
                .andRespond(withSuccess("[{\"id\":1,\"name\":\"ACME\"}]", MediaType.APPLICATION_JSON));

        Object result = client.call("res.partner", "search_read", Map.of("domain", List.of()));

        assertInstanceOf(List.class, result);
        assertEquals(1, ((List<?>) result).size());
        server.verify();
    }

    @Test
    void rejectsWriteMethod() {
        assertThrows(IllegalArgumentException.class,
                () -> client.call("res.partner", "write", Map.of()));
    }

    @Test
    void mapsUnauthorizedToAuthException() {
        server.expect(requestTo("http://odoo.test/json/2/res.partner/search_count"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        assertThrows(OdooAuthException.class,
                () -> client.call("res.partner", "search_count", Map.of("domain", List.of())));
    }

    @Test
    void mapsMissingModelToModelNotFoundException() {
        server.expect(requestTo("http://odoo.test/json/2/sale.order/search_count"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"message\":\"the model 'sale.order' does not exist\"}"));
        assertThrows(OdooModelNotFoundException.class,
                () -> client.call("sale.order", "search_count", Map.of("domain", List.of())));
    }

    @Test
    void mapsServerErrorToUnavailable() {
        server.expect(requestTo("http://odoo.test/json/2/res.partner/search_count"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
        assertThrows(OdooUnavailableException.class,
                () -> client.call("res.partner", "search_count", Map.of("domain", List.of())));
    }

    @Test
    void modelExistsReturnsFalseOnMissingModel() {
        server.expect(requestTo("http://odoo.test/json/2/crm.lead/search_count"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"message\":\"the model 'crm.lead' does not exist\"}"));
        assertFalse(client.modelExists("crm.lead"));
    }

    @Test
    void modelExistsReturnsTrueWhenCallSucceeds() {
        server.expect(requestTo("http://odoo.test/json/2/res.partner/search_count"))
                .andRespond(withSuccess("38", MediaType.APPLICATION_JSON));
        assertTrue(client.modelExists("res.partner"));
    }
}
