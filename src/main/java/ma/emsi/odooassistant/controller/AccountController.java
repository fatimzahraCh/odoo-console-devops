package ma.emsi.odooassistant.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import ma.emsi.odooassistant.dto.PasswordChangeDTO;
import ma.emsi.odooassistant.dto.ProfileDTO;
import ma.emsi.odooassistant.dto.ProfileUpdateDTO;
import ma.emsi.odooassistant.service.UserService;

@RestController
@RequestMapping("/api/account")
public class AccountController {

    private final UserService userService;

    public AccountController(UserService userService) {
        this.userService = userService;
    }

    // Consulter son profil
    @GetMapping
    public ResponseEntity<ProfileDTO> profile(Authentication auth) {
        return ResponseEntity.ok(userService.getProfile(auth.getName()));
    }

    // Modifier le nom
    @PutMapping("/profile")
    public ResponseEntity<ProfileDTO> updateProfile(Authentication auth,
                                                    @Valid @RequestBody ProfileUpdateDTO request) {
        return ResponseEntity.ok(userService.updateProfile(auth.getName(), request));
    }

    // Modifier le mot de passe
    @PutMapping("/password")
    public ResponseEntity<Void> updatePassword(Authentication auth,
                                               @Valid @RequestBody PasswordChangeDTO request) {
        userService.changePassword(auth.getName(), request);
        return ResponseEntity.ok().build();
    }
}
