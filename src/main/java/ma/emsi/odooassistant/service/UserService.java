package ma.emsi.odooassistant.service;

import ma.emsi.odooassistant.dto.LoginRequestDTO;
import ma.emsi.odooassistant.dto.PasswordChangeDTO;
import ma.emsi.odooassistant.dto.ProfileDTO;
import ma.emsi.odooassistant.dto.ProfileUpdateDTO;
import ma.emsi.odooassistant.dto.RegisterRequestDTO;
import ma.emsi.odooassistant.dto.TokenResponseDTO;
import ma.emsi.odooassistant.dto.UserDTO;

public interface UserService {

    UserDTO register(RegisterRequestDTO request);

    TokenResponseDTO login(LoginRequestDTO request);

    ProfileDTO getProfile(String email);

    ProfileDTO updateProfile(String email, ProfileUpdateDTO request);

    void changePassword(String email, PasswordChangeDTO request);
}
