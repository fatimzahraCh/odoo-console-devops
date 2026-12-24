package ma.emsi.odooassistant.odoo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;

import ma.emsi.odooassistant.odoo.exception.OdooAuthException;
import ma.emsi.odooassistant.odoo.exception.OdooBadRequestException;
import ma.emsi.odooassistant.odoo.exception.OdooException;
import ma.emsi.odooassistant.odoo.exception.OdooUnavailableException;

class OdooErreursTest {

    private MockRestServiceServer serveur;
    private OdooJson2Client client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://odoo.test");
        serveur = MockRestServiceServer.bindTo(builder).build();
        client = new OdooJson2Client(builder.build(), "base", "test-key");
    }

    private void odooRepond(ResponseCreator reponse) {
        serveur.expect(requestTo("http://odoo.test/json/2/res.partner/search_count")).andRespond(reponse);
    }

    private <T extends OdooException> void verifie(Class<T> attendue, HttpStatus statut) {
        T erreur = assertThrows(attendue, () -> client.call("res.partner", "search_count", null));
        assertEquals(statut, erreur.getStatus());
    }

    @Test
    void unAccesInterditEstUneErreurDAuthentification() {
        odooRepond(withStatus(HttpStatus.FORBIDDEN));
        verifie(OdooAuthException.class, HttpStatus.BAD_GATEWAY);
    }

    @Test
    void uneRequeteInvalideEstSignalee() {
        odooRepond(withStatus(HttpStatus.BAD_REQUEST));
        verifie(OdooBadRequestException.class, HttpStatus.BAD_GATEWAY);
    }

    @Test
    void uneAdresseInconnueNEstPasUnModuleAbsent() {
        odooRepond(withStatus(HttpStatus.NOT_FOUND));
        verifie(OdooBadRequestException.class, HttpStatus.BAD_GATEWAY);
    }

    @Test
    void uneCoupureReseauRendOdooIndisponible() {
        odooRepond(withException(new IOException("coupure")));
        verifie(OdooUnavailableException.class, HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void uneReponseIllisibleRendOdooIndisponible() {
        odooRepond(withSuccess("{illisible", MediaType.APPLICATION_JSON));
        verifie(OdooUnavailableException.class, HttpStatus.SERVICE_UNAVAILABLE);
    }
}
