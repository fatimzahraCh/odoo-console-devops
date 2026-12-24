package ma.emsi.odooassistant.controller;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import ma.emsi.odooassistant.dto.admin.AdminUserDTO;
import ma.emsi.odooassistant.dto.admin.CreateUserDTO;
import ma.emsi.odooassistant.dto.admin.UserOdooLinkUpdateDTO;
import ma.emsi.odooassistant.dto.admin.UserRoleUpdateDTO;
import ma.emsi.odooassistant.security.AuthorizationRules;
import ma.emsi.odooassistant.service.AdminUserService;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize(AuthorizationRules.ADMIN)
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    public List<AdminUserDTO> list() {
        return adminUserService.list();
    }

    @PostMapping
    public AdminUserDTO createUser(@Valid @RequestBody CreateUserDTO request) {
        return adminUserService.createUser(request);
    }

    @DeleteMapping("/{id}")
    public void deleteUser(@PathVariable Long id, Authentication authentication) {
        adminUserService.deleteUser(id, authentication != null ? authentication.getName() : null);
    }

    @PutMapping("/{id}/role")
    public AdminUserDTO updateRole(@PathVariable Long id,
                                   @Valid @RequestBody UserRoleUpdateDTO request,
                                   Authentication authentication) {
        return adminUserService.updateRole(id, request, authentication.getName());
    }

    @PutMapping("/{id}/odoo-user")
    public AdminUserDTO updateOdooUser(@PathVariable Long id,
                                       @Valid @RequestBody UserOdooLinkUpdateDTO request) {
        return adminUserService.updateOdooUser(id, request);
    }
}
