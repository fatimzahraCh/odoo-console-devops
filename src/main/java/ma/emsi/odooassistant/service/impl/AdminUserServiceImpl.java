package ma.emsi.odooassistant.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import ma.emsi.odooassistant.dto.admin.AdminUserDTO;
import ma.emsi.odooassistant.dto.admin.CreateUserDTO;
import ma.emsi.odooassistant.dto.admin.UserOdooLinkUpdateDTO;
import ma.emsi.odooassistant.dto.admin.UserRoleUpdateDTO;
import ma.emsi.odooassistant.entity.Role;
import ma.emsi.odooassistant.entity.UserEntity;
import ma.emsi.odooassistant.mapper.UserMapper;
import ma.emsi.odooassistant.repository.UserRepository;
import ma.emsi.odooassistant.service.AdminUserService;
import ma.emsi.odooassistant.odoo.OdooJson2Client;
import ma.emsi.odooassistant.odoo.exception.OdooModelNotFoundException;

@Service
public class AdminUserServiceImpl implements AdminUserService {

    private final UserRepository repository;
    private final UserMapper mapper;
    private final PasswordEncoder passwordEncoder;
    private final OdooJson2Client odooJson2Client;

    public AdminUserServiceImpl(UserRepository repository, UserMapper mapper, PasswordEncoder passwordEncoder, OdooJson2Client odooJson2Client) {
        this.repository = repository;
        this.mapper = mapper;
        this.passwordEncoder = passwordEncoder;
        this.odooJson2Client = odooJson2Client;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdminUserDTO> list() {
        return mapper.toAdminDtoList(repository.findAllByOrderByIdAsc());
    }

    @Override
    @Transactional
    public AdminUserDTO updateRole(Long id, UserRoleUpdateDTO request, String currentEmail) {
        UserEntity entity = find(id);
        if (entity.getRole() == Role.ADMIN && request.role() != Role.ADMIN
                && entity.getEmail().equals(currentEmail)
                && repository.countByRole(Role.ADMIN) <= 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Impossible de retirer le dernier administrateur.");
        }
        entity.setRole(request.role());
        return mapper.toAdminDto(repository.save(entity));
    }

    @Override
    @Transactional
    public AdminUserDTO updateOdooUser(Long id, UserOdooLinkUpdateDTO request) {
        UserEntity entity = find(id);
        entity.setOdooUserId(request.odooUserId());
        return mapper.toAdminDto(repository.save(entity));
    }

    @Override
    @Transactional
    public AdminUserDTO createUser(CreateUserDTO request) {
        if (repository.existsByEmail(request.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email déjà utilisé");
        }
        UserEntity entity = new UserEntity();
        entity.setNom(request.nom());
        entity.setEmail(request.email());
        entity.setMotDePasseHash(passwordEncoder.encode(request.motDePasse()));
        entity.setRole(request.role());

        if (request.role() == Role.COMMERCIAL) {
            try {
                Long adminOdooId = getBootstrapAdminOdooId();
                entity.setOdooUserId(adminOdooId);
            } catch (Exception e) {
                System.err.println("Impossible de trouver l'ID Odoo de l'admin bootstrap : " + e.getMessage());
            }
        }

        return mapper.toAdminDto(repository.save(entity));
    }

    @SuppressWarnings("unchecked")
    private Long getBootstrapAdminOdooId() {
        try {
            Object usersObj = odooJson2Client.call("res.users", "search_read",
                    Map.of("domain", List.of(List.<Object>of("login", "=", "admin")),
                            "fields", List.of("id")));
            List<Map<String, Object>> users = (List<Map<String, Object>>) usersObj;
            if (users != null && !users.isEmpty()) {
                Object idObj = users.get(0).get("id");
                if (idObj instanceof Number) {
                    return ((Number) idObj).longValue();
                }
                return Long.parseLong(idObj.toString());
            }
        } catch (Exception e) {
            System.err.println("Erreur recherche admin Odoo : " + e.getMessage());
        }
        return 1L;
    }

    @Override
    @Transactional
    public void deleteUser(Long id, String currentEmail) {
        UserEntity entity = find(id);
        if (currentEmail != null && entity.getEmail().equals(currentEmail)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Impossible de supprimer votre propre compte.");
        }
        if (entity.getRole() == Role.ADMIN && repository.countByRole(Role.ADMIN) <= 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Impossible de supprimer le dernier administrateur.");
        }
        repository.deleteById(id);
    }

    private UserEntity find(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Utilisateur introuvable."));
    }
}
