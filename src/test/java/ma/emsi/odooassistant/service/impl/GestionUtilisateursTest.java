package ma.emsi.odooassistant.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import ma.emsi.odooassistant.dto.admin.AdminUserDTO;
import ma.emsi.odooassistant.dto.admin.CreateUserDTO;
import ma.emsi.odooassistant.dto.admin.UserOdooLinkUpdateDTO;
import ma.emsi.odooassistant.dto.admin.UserRoleUpdateDTO;
import ma.emsi.odooassistant.entity.Role;
import ma.emsi.odooassistant.entity.UserEntity;
import ma.emsi.odooassistant.mapper.UserMapper;
import ma.emsi.odooassistant.odoo.OdooJson2Client;
import ma.emsi.odooassistant.odoo.exception.OdooUnavailableException;
import ma.emsi.odooassistant.repository.UserRepository;

class GestionUtilisateursTest {

    private UserRepository repository;
    private UserMapper mapper;
    private OdooJson2Client odoo;
    private AdminUserServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = mock(UserRepository.class);
        mapper = mock(UserMapper.class);
        odoo = mock(OdooJson2Client.class);
        PasswordEncoder encodeur = mock(PasswordEncoder.class);
        when(encodeur.encode(any())).thenReturn("empreinte");
        service = new AdminUserServiceImpl(repository, mapper, encodeur, odoo);
    }

    private UserEntity creer(Role role) {
        service.createUser(new CreateUserDTO("Nadia", "nadia@example.com", "exemple-1234", role));
        ArgumentCaptor<UserEntity> enregistre = ArgumentCaptor.forClass(UserEntity.class);
        verify(repository).save(enregistre.capture());
        return enregistre.getValue();
    }

    private void odooRepond(Object reponse) {
        when(odoo.call(any(), any(), any())).thenReturn(reponse);
    }

    @Test
    void laListeVientDuDepot() {
        List<AdminUserDTO> attendu = List.of(new AdminUserDTO(1L, "Nadia", "nadia@example.com", Role.ADMIN, null));
        when(mapper.toAdminDtoList(any())).thenReturn(attendu);

        assertSame(attendu, service.list());
    }

    @Test
    void unAdministrateurCreeNEstPasLieAOdoo() {
        UserEntity cree = creer(Role.ADMIN);

        assertEquals("Nadia", cree.getNom());
        assertEquals("nadia@example.com", cree.getEmail());
        assertEquals("empreinte", cree.getMotDePasseHash());
        assertNull(cree.getOdooUserId());
    }

    @Test
    void unCommercialCreeEstLieAOdoo() {
        odooRepond(List.of(Map.of("id", 2)));
        assertEquals(2L, creer(Role.COMMERCIAL).getOdooUserId());
    }

    @Test
    void lIdentifiantOdooPeutEtreUnTexte() {
        odooRepond(List.of(Map.of("id", "15")));
        assertEquals(15L, creer(Role.COMMERCIAL).getOdooUserId());
    }

    @Test
    void lIdentifiantParDefautSertSiOdooNeTrouvePersonne() {
        odooRepond(List.of());
        assertEquals(1L, creer(Role.COMMERCIAL).getOdooUserId());
    }

    @Test
    void lIdentifiantParDefautSertSiOdooEstArrete() {
        when(odoo.call(any(), any(), any())).thenThrow(new OdooUnavailableException("arrete"));
        assertEquals(1L, creer(Role.COMMERCIAL).getOdooUserId());
    }

    @Test
    void unEmailDejaUtiliseEstRefuse() {
        when(repository.existsByEmail("nadia@example.com")).thenReturn(true);
        CreateUserDTO demande = new CreateUserDTO("Nadia", "nadia@example.com", "exemple-1234", Role.ADMIN);

        ResponseStatusException erreur = assertThrows(ResponseStatusException.class,
                () -> service.createUser(demande));

        assertEquals(409, erreur.getStatusCode().value());
        verify(repository, never()).save(any());
    }

    @Test
    void leLienOdooPeutEtreModifie() {
        UserEntity utilisateur = new UserEntity();
        when(repository.findById(3L)).thenReturn(Optional.of(utilisateur));

        service.updateOdooUser(3L, new UserOdooLinkUpdateDTO(21L));

        assertEquals(21L, utilisateur.getOdooUserId());
        verify(repository).save(utilisateur);
    }

    @Test
    void unAdministrateurPeutEtreRetrogradeSIlEnResteUnAutre() {
        UserEntity administrateur = new UserEntity();
        administrateur.setEmail("nadia@example.com");
        administrateur.setRole(Role.ADMIN);
        when(repository.findById(3L)).thenReturn(Optional.of(administrateur));
        when(repository.countByRole(Role.ADMIN)).thenReturn(2L);

        service.updateRole(3L, new UserRoleUpdateDTO(Role.COMMERCIAL), "nadia@example.com");

        assertEquals(Role.COMMERCIAL, administrateur.getRole());
    }

    @Test
    void unUtilisateurInconnuRenvoie404() {
        ResponseStatusException erreur = assertThrows(ResponseStatusException.class,
                () -> service.deleteUser(99L, null));

        assertEquals(404, erreur.getStatusCode().value());
    }
}
