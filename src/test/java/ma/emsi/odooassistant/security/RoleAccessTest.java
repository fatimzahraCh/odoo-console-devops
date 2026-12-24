package ma.emsi.odooassistant.security;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import ma.emsi.odooassistant.dto.report.ReportResponse;
import ma.emsi.odooassistant.entity.Role;
import ma.emsi.odooassistant.entity.UserEntity;
import ma.emsi.odooassistant.repository.UserRepository;
import ma.emsi.odooassistant.service.AdminUserService;
import ma.emsi.odooassistant.service.OdooQueryService;

@SpringBootTest
@AutoConfigureMockMvc
class RoleAccessTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository userRepository;

    @MockitoBean
    private OdooQueryService odooQueryService;

    @MockitoBean
    private AdminUserService adminUserService;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
    }

    @Test
    void commercialCannotReadGlobalRankings() throws Exception {
        String token = createUser("commercial@example.com", Role.COMMERCIAL);

        mockMvc.perform(get("/api/odoo/sales/top-sellers")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    void directionCanReadGlobalRankings() throws Exception {
        String token = createUser("direction@example.com", Role.ADMIN);
        org.mockito.Mockito.when(odooQueryService.topSellers(20, null, null))
                .thenReturn(new ReportResponse("test", java.util.List.of(), java.util.List.of(), null));

        mockMvc.perform(get("/api/odoo/sales/top-sellers")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void commercialCannotAccessAdminEndpoints() throws Exception {
        String token = createUser("commercial@example.com", Role.COMMERCIAL);

        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    void adminCanDeleteUserAndReceivesDetailedErrorOnBadRequest() throws Exception {
        String token = createUser("admin@example.com", Role.ADMIN);

        mockMvc.perform(delete("/api/admin/users/2")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        verify(adminUserService).deleteUser(2L, "admin@example.com");

        doThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Impossible de supprimer le dernier administrateur."))
                .when(adminUserService).deleteUser(1L, "admin@example.com");

        mockMvc.perform(delete("/api/admin/users/1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Impossible de supprimer le dernier administrateur."));
    }

    private String createUser(String email, Role role) {
        UserEntity entity = new UserEntity();
        entity.setNom("Test");
        entity.setEmail(email);
        entity.setMotDePasseHash("unused");
        entity.setRole(role);
        userRepository.save(entity);
        return jwtService.generateToken(email, role);
    }
}
