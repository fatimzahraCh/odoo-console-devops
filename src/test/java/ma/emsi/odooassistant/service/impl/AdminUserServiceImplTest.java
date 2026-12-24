package ma.emsi.odooassistant.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import ma.emsi.odooassistant.dto.admin.UserRoleUpdateDTO;
import ma.emsi.odooassistant.entity.Role;
import ma.emsi.odooassistant.entity.UserEntity;
import ma.emsi.odooassistant.mapper.UserMapper;
import ma.emsi.odooassistant.odoo.OdooJson2Client;
import ma.emsi.odooassistant.repository.UserRepository;

class AdminUserServiceImplTest {

    private UserRepository repository;
    private UserMapper mapper;
    private AdminUserServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = mock(UserRepository.class);
        mapper = mock(UserMapper.class);
        var odooClient = mock(OdooJson2Client.class);
        service = new AdminUserServiceImpl(repository, mapper, mock(org.springframework.security.crypto.password.PasswordEncoder.class), odooClient);
    }

    @Test
    void lastAdminCannotBecomeRegularUser() {
        UserEntity admin = user(1L, "admin@example.com", Role.ADMIN);
        when(repository.findById(1L)).thenReturn(Optional.of(admin));
        when(repository.countByRole(Role.ADMIN)).thenReturn(1L);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.updateRole(1L, new UserRoleUpdateDTO(Role.COMMERCIAL),
                        "admin@example.com"));

        assertEquals(400, ex.getStatusCode().value());
        verify(repository, never()).save(any(UserEntity.class));
    }

    @Test
    void adminCanChangeAnotherUsersRole() {
        UserEntity commercial = user(2L, "commercial@example.com", Role.COMMERCIAL);
        when(repository.findById(2L)).thenReturn(Optional.of(commercial));
        when(repository.save(commercial)).thenReturn(commercial);

        service.updateRole(2L, new UserRoleUpdateDTO(Role.ADMIN), "admin@example.com");

        assertEquals(Role.ADMIN, commercial.getRole());
        verify(repository).save(commercial);
    }

    @Test
    void lastAdminCannotBeDeleted() {
        UserEntity admin = user(1L, "admin@example.com", Role.ADMIN);
        when(repository.findById(1L)).thenReturn(Optional.of(admin));
        when(repository.countByRole(Role.ADMIN)).thenReturn(1L);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.deleteUser(1L, "other-admin@example.com"));

        assertEquals(400, ex.getStatusCode().value());
        verify(repository, never()).deleteById(any());
    }

    @Test
    void adminCannotDeleteSelf() {
        UserEntity admin = user(1L, "admin@example.com", Role.ADMIN);
        when(repository.findById(1L)).thenReturn(Optional.of(admin));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.deleteUser(1L, "admin@example.com"));

        assertEquals(400, ex.getStatusCode().value());
        verify(repository, never()).deleteById(any());
    }

    @Test
    void adminCanDeleteAnotherUser() {
        UserEntity commercial = user(2L, "commercial@example.com", Role.COMMERCIAL);
        when(repository.findById(2L)).thenReturn(Optional.of(commercial));

        service.deleteUser(2L, "admin@example.com");

        verify(repository).deleteById(2L);
    }

    private static UserEntity user(Long id, String email, Role role) {
        UserEntity entity = new UserEntity();
        entity.setId(id);
        entity.setEmail(email);
        entity.setRole(role);
        return entity;
    }
}
