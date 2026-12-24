package ma.emsi.odooassistant.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import ma.emsi.odooassistant.entity.Role;
import ma.emsi.odooassistant.entity.UserEntity;
import ma.emsi.odooassistant.repository.UserRepository;

class BootstrapAdminRunnerTest {

    @Test
    void createsFirstAdminFromConfiguredCredentials() {
        UserRepository repository = mock(UserRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(repository.countByRole(Role.ADMIN)).thenReturn(0L);
        when(repository.findByEmail("admin@example.com")).thenReturn(Optional.empty());
        when(encoder.encode("secret123")).thenReturn("encoded");
        BootstrapAdminRunner runner = new BootstrapAdminRunner(
                repository, encoder, "admin@example.com", "secret123");

        runner.run(null);

        ArgumentCaptor<UserEntity> captor = ArgumentCaptor.forClass(UserEntity.class);
        verify(repository).save(captor.capture());
        assertEquals("admin@example.com", captor.getValue().getEmail());
        assertEquals(Role.ADMIN, captor.getValue().getRole());
        assertEquals("encoded", captor.getValue().getMotDePasseHash());
    }

    @Test
    void doesNothingWhenAdminAlreadyExists() {
        UserRepository repository = mock(UserRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(repository.countByRole(Role.ADMIN)).thenReturn(1L);
        BootstrapAdminRunner runner = new BootstrapAdminRunner(
                repository, encoder, "admin@example.com", "secret123");

        runner.run(null);

        org.mockito.Mockito.verify(repository, org.mockito.Mockito.never()).save(any(UserEntity.class));
    }
}
