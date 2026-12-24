package ma.emsi.odooassistant.service;

import java.util.List;

import ma.emsi.odooassistant.dto.admin.AdminUserDTO;
import ma.emsi.odooassistant.dto.admin.UserOdooLinkUpdateDTO;
import ma.emsi.odooassistant.dto.admin.UserRoleUpdateDTO;
import ma.emsi.odooassistant.dto.admin.CreateUserDTO;

public interface AdminUserService {

    List<AdminUserDTO> list();

    AdminUserDTO updateRole(Long id, UserRoleUpdateDTO request, String currentEmail);

    AdminUserDTO updateOdooUser(Long id, UserOdooLinkUpdateDTO request);

    AdminUserDTO createUser(CreateUserDTO request);

    void deleteUser(Long id, String currentEmail);
}
