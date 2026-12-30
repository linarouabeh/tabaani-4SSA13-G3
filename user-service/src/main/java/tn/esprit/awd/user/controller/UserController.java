package tn.esprit.awd.user.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.esprit.awd.user.controller.UserDtos.UserRequest;
import tn.esprit.awd.user.controller.UserDtos.UserResponse;
import tn.esprit.awd.user.entity.Role;
import tn.esprit.awd.user.service.UserService;
import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/utilisateurs")
@Tag(name = "Utilisateurs", description = "Clients, propriétaires et agents de la plateforme de location")
public class UserController {

    private final UserService service;

    public UserController(UserService service) { this.service = service; }

    @GetMapping
    @Operation(summary = "Lister les utilisateurs (filtre role optionnel)")
    public List<UserResponse> list(@RequestParam(required = false) Role role) { return service.list(role); }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un utilisateur (utilisé par VEHICLE-RENTAL-SERVICE via OpenFeign)")
    public UserResponse get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        UserResponse u = service.get(id);
        if (jwt != null && !isStaff(jwt) && !u.email().equalsIgnoreCase(jwt.getClaimAsString("email")))
            throw new AccessDeniedException("Not your profile");
        return u;
    }

    @GetMapping("/me")
    @Operation(summary = "Profil de l'utilisateur connecté (e-mail vérifié du jeton)")
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        if (jwt == null || !Boolean.TRUE.equals(jwt.getClaimAsBoolean("email_verified")))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "A verified e-mail is required");
        return service.findOrCreateClient(jwt.getClaimAsString("email"), jwt.getClaimAsString("name"));
    }

    @PutMapping("/me")
    @Operation(summary = "Modifier son propre profil (ni e-mail ni rôle)")
    public UserResponse updateMe(@AuthenticationPrincipal Jwt jwt, @RequestBody java.util.Map<String, String> body) {
        if (jwt == null || !Boolean.TRUE.equals(jwt.getClaimAsBoolean("email_verified")))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "A verified e-mail is required");
        return service.updateMine(jwt.getClaimAsString("email"), body.get("fullName"), body.get("phone"), body.get("city"));
    }

    private static boolean isStaff(Jwt jwt) {
        java.util.Map<String, Object> realm = jwt.getClaimAsMap("realm_access");
        Object roles = realm == null ? null : realm.get("roles");
        return roles instanceof java.util.Collection<?> r
                && (r.contains("ADMIN") || r.contains("AGENT") || r.contains("SERVICE"));
    }

    @PostMapping
    @Operation(summary = "Créer un utilisateur")
    public ResponseEntity<UserResponse> create(@Valid @RequestBody UserRequest r) {
        UserResponse c = service.create(r);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(c.id()).toUri();
        return ResponseEntity.created(location).body(c);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un utilisateur")
    public UserResponse update(@PathVariable Long id, @Valid @RequestBody UserRequest r) { return service.update(id, r); }

    @PatchMapping("/{id}/active")
    @Operation(summary = "Activer / désactiver un compte")
    public UserResponse setActive(@PathVariable Long id, @RequestParam boolean value) { return service.setActive(id, value); }

    @DeleteMapping("/{id}")
    @Operation(summary = "Supprimer un utilisateur")
    public ResponseEntity<Void> delete(@PathVariable Long id) { service.delete(id); return ResponseEntity.noContent().build(); }
}
