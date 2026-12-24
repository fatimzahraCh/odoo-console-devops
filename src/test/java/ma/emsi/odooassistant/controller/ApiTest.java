package ma.emsi.odooassistant.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import ma.emsi.odooassistant.dto.alert.AlertDto;
import ma.emsi.odooassistant.entity.Role;
import ma.emsi.odooassistant.entity.UserEntity;
import ma.emsi.odooassistant.odoo.OdooJson2Client;
import ma.emsi.odooassistant.odoo.exception.OdooUnavailableException;
import ma.emsi.odooassistant.repository.UserRepository;
import ma.emsi.odooassistant.security.JwtService;
import ma.emsi.odooassistant.service.AlertService;
import ma.emsi.odooassistant.service.OdooQueryService;

/** Parcourt l'API de bout en bout (securite, controleurs, services, base H2) ; seul Odoo est simule. */
@SpringBootTest
@AutoConfigureMockMvc
class ApiTest {

    private static final String ADMIN = "admin@example.com";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private UserRepository utilisateurs;
    @Autowired
    private PasswordEncoder encodeur;
    @MockitoBean
    private OdooQueryService rapports;
    @MockitoBean
    private AlertService alertes;
    @MockitoBean
    private OdooJson2Client odoo;

    private String jeton;

    @BeforeEach
    void setUp() {
        utilisateurs.deleteAll();
        enregistrer(ADMIN, Role.ADMIN);
        jeton = jwtService.generateToken(ADMIN, Role.ADMIN);
    }

    private UserEntity enregistrer(String email, Role role) {
        UserEntity utilisateur = new UserEntity();
        utilisateur.setNom("Test");
        utilisateur.setEmail(email);
        utilisateur.setMotDePasseHash(encodeur.encode("exemple-1234"));
        utilisateur.setRole(role);
        return utilisateurs.save(utilisateur);
    }

    private ResultActions appeler(MockHttpServletRequestBuilder requete) throws Exception {
        return mockMvc.perform(requete.header("Authorization", "Bearer " + jeton));
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder requete, String corps) {
        return requete.contentType(MediaType.APPLICATION_JSON).content(corps);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/dashboard", "/sales/report", "/sales/top-products", "/sales/top-customers", "/sales/top-sellers",
            "/sales/by-team", "/sales/orders", "/sales/orders/42/lines", "/sales/customers/5/orders",
            "/products/search?q=bureau", "/products/low-stock", "/products/2/stock", "/crm/pipeline",
            "/crm/stages", "/crm/users", "/crm/opportunities", "/crm/opportunities/9", "/customers/at-risk",
            "/compare", "/opportunities/dormant", "/deliveries/late"})
    void chaqueRapportEstAccessibleALAdministrateur(String chemin) throws Exception {
        appeler(get("/api/odoo" + chemin)).andExpect(status().isOk());
    }

    @Test
    void lesParametresSontTransmisAuService() throws Exception {
        appeler(get("/api/odoo/crm/opportunities?stage=1&user=7&limit=5")).andExpect(status().isOk());
        appeler(get("/api/odoo/products/low-stock")).andExpect(status().isOk());

        verify(rapports).crmOpportunities(1L, 7L, 5);
        verify(rapports).lowStock(5, 5);
    }

    @Test
    void unePanneOdooDonneUnMessageClair() throws Exception {
        when(rapports.crmPipeline()).thenThrow(new OdooUnavailableException("Odoo est injoignable"));

        appeler(get("/api/odoo/crm/pipeline"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").value("SERVICE_UNAVAILABLE"))
                .andExpect(jsonPath("$.message").value("Odoo est injoignable"));
    }

    @Test
    void unVisiteurPeutCreerSonCompteEtSeConnecter() throws Exception {
        String compte = "{\"nom\":\"Nadia\",\"email\":\"nadia@example.com\",\"motDePasse\":\"exemple-1234\"}";
        mockMvc.perform(json(post("/api/auth/register"), compte))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("COMMERCIAL"));
        mockMvc.perform(json(post("/api/auth/register"), compte)).andExpect(status().isConflict());

        mockMvc.perform(json(post("/api/auth/login"), compte))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
        mockMvc.perform(json(post("/api/auth/login"),
                        "{\"email\":\"nadia@example.com\",\"motDePasse\":\"incorrect\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void lUtilisateurGereSonProfil() throws Exception {
        appeler(get("/api/account")).andExpect(status().isOk()).andExpect(jsonPath("$.email").value(ADMIN));
        appeler(json(put("/api/account/profile"), "{\"nom\":\"Nouveau nom\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nom").value("Nouveau nom"));
    }

    @Test
    void leMotDePasseNeChangeQuAvecLAncien() throws Exception {
        appeler(json(put("/api/account/password"),
                "{\"ancienMotDePasse\":\"incorrect\",\"nouveauMotDePasse\":\"exemple-5678\"}"))
                .andExpect(status().isBadRequest());
        appeler(json(put("/api/account/password"),
                "{\"ancienMotDePasse\":\"exemple-1234\",\"nouveauMotDePasse\":\"exemple-5678\"}"))
                .andExpect(status().isOk());

        String empreinte = utilisateurs.findByEmail(ADMIN).orElseThrow().getMotDePasseHash();
        assertTrue(encodeur.matches("exemple-5678", empreinte));
    }

    @Test
    void lAdministrateurGereLesUtilisateurs() throws Exception {
        when(odoo.call(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any())).thenReturn(List.of());
        appeler(json(post("/api/admin/users"),
                "{\"nom\":\"Marc\",\"email\":\"marc@example.com\",\"motDePasse\":\"exemple-1234\","
                        + "\"role\":\"COMMERCIAL\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.odooUserId").value(1));
        appeler(get("/api/admin/users")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));

        Long id = utilisateurs.findByEmail("marc@example.com").orElseThrow().getId();
        appeler(json(put("/api/admin/users/" + id + "/odoo-user"), "{\"odooUserId\":21}"))
                .andExpect(status().isOk());
        appeler(json(put("/api/admin/users/" + id + "/role"), "{\"role\":\"ADMIN\"}"))
                .andExpect(status().isOk());

        UserEntity marc = utilisateurs.findByEmail("marc@example.com").orElseThrow();
        assertEquals(21L, marc.getOdooUserId());
        assertEquals(Role.ADMIN, marc.getRole());
        appeler(delete("/api/admin/users/" + id)).andExpect(status().isOk());
        assertFalse(utilisateurs.existsByEmail("marc@example.com"));
    }

    @Test
    void lAdministrateurConsulteLesAlertes() throws Exception {
        AlertDto alerte = new AlertDto(1L, "LATE_DELIVERIES", "WARNING", "titre", "message", 1, null, true);
        when(alertes.list(true)).thenReturn(List.of(alerte));
        when(alertes.unreadCount()).thenReturn(3L);
        when(alertes.acknowledge(1L)).thenReturn(alerte);
        when(alertes.evaluate()).thenReturn(2);

        appeler(get("/api/alerts?unread=true")).andExpect(jsonPath("$[0].type").value("LATE_DELIVERIES"));
        appeler(get("/api/alerts/unread-count")).andExpect(jsonPath("$.count").value(3));
        appeler(post("/api/alerts/1/ack")).andExpect(jsonPath("$.acknowledged").value(true));
        appeler(post("/api/alerts/evaluate")).andExpect(jsonPath("$.created").value(2));
    }
}
