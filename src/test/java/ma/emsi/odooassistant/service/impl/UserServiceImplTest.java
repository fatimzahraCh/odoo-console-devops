package ma.emsi.odooassistant.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

import ma.emsi.odooassistant.dto.RegisterRequestDTO;
import ma.emsi.odooassistant.dto.UserDTO;
import ma.emsi.odooassistant.entity.Role;
import ma.emsi.odooassistant.entity.UserEntity;
import ma.emsi.odooassistant.mapper.UserMapper;
import ma.emsi.odooassistant.repository.UserRepository;
import ma.emsi.odooassistant.security.JwtService;

class UserServiceImplTest {

    @Test
    void registerAlwaysCreatesCommercialUser() {
        UserRepository repository = mock(UserRepository.class);
        UserMapper mapper = mock(UserMapper.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        AuthenticationManager authenticationManager = mock(AuthenticationManager.class);
        JwtService jwtService = mock(JwtService.class);
        UserServiceImpl service = new UserServiceImpl(
                repository, mapper, encoder, authenticationManager, jwtService);

        UserEntity entity = new UserEntity();
        entity.setRole(Role.ADMIN);
        when(repository.existsByEmail("commercial@example.com")).thenReturn(false);
        when(mapper.toEntity(any(RegisterRequestDTO.class))).thenReturn(entity);
        when(encoder.encode("password123")).thenReturn("encoded");
        when(repository.save(entity)).thenReturn(entity);
        when(mapper.toDto(entity)).thenReturn(
                new UserDTO(1L, "Commercial", "commercial@example.com", Role.COMMERCIAL, null));

        UserDTO result = service.register(new RegisterRequestDTO(
                "Commercial", "commercial@example.com", "password123", "COMMERCIAL"));

        ArgumentCaptor<UserEntity> captor = ArgumentCaptor.forClass(UserEntity.class);
        org.mockito.Mockito.verify(repository).save(captor.capture());
        assertEquals(Role.COMMERCIAL, captor.getValue().getRole());
        assertEquals(Role.COMMERCIAL, result.role());
    }
}
