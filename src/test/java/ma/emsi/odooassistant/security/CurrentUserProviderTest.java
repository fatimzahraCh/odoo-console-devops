package ma.emsi.odooassistant.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import ma.emsi.odooassistant.entity.Role;
import ma.emsi.odooassistant.entity.UserEntity;
import ma.emsi.odooassistant.repository.UserRepository;

class CurrentUserProviderTest {

    private final UserRepository repository = mock(UserRepository.class);
    private final CurrentUserProvider provider = new CurrentUserProvider(repository);

    @AfterEach
    void nettoyer() {
        SecurityContextHolder.clearContext();
    }

    private static void connecter(String nom) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(nom, null, List.of()));
    }

    @Test
    void renvoieLUtilisateurConnecte() {
        UserEntity utilisateur = new UserEntity();
        utilisateur.setId(3L);
        utilisateur.setRole(Role.COMMERCIAL);
        utilisateur.setOdooUserId(17L);
        when(repository.findByEmail("marc@example.com")).thenReturn(Optional.of(utilisateur));
        connecter("marc@example.com");

        assertEquals(new CurrentUser(3L, Role.COMMERCIAL, 17L), provider.current());
    }

    @Test
    void refuseSansConnexion() {
        assertThrows(AuthenticationCredentialsNotFoundException.class, provider::current);
    }

    @Test
    void refuseUnVisiteurAnonyme() {
        connecter("anonymousUser");
        assertThrows(AuthenticationCredentialsNotFoundException.class, provider::current);
    }

    @Test
    void refuseUneConnexionNonValidee() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("marc@example.com", "x"));
        assertThrows(AuthenticationCredentialsNotFoundException.class, provider::current);
    }

    @Test
    void refuseUnCompteSupprime() {
        when(repository.findByEmail("parti@example.com")).thenReturn(Optional.empty());
        connecter("parti@example.com");
        assertThrows(AuthenticationCredentialsNotFoundException.class, provider::current);
    }
}
