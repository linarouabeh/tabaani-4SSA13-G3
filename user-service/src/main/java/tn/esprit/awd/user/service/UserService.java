package tn.esprit.awd.user.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.awd.user.controller.UserDtos.UserRequest;
import tn.esprit.awd.user.controller.UserDtos.UserResponse;
import tn.esprit.awd.user.entity.AppUser;
import tn.esprit.awd.user.entity.Role;
import tn.esprit.awd.user.exception.ConflictException;
import tn.esprit.awd.user.exception.NotFoundException;
import tn.esprit.awd.user.repository.UserRepository;
import java.util.List;

@Service
@Transactional
public class UserService {

    private final UserRepository repo;

    public UserService(UserRepository repo) { this.repo = repo; }

    @Transactional(readOnly = true)
    public List<UserResponse> list(Role role) {
        return (role == null ? repo.findAll() : repo.findByRole(role)).stream().map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long id) { return UserResponse.from(find(id)); }

    @Transactional(readOnly = true)
    public UserResponse byEmail(String email) {
        return repo.findByEmailIgnoreCase(email).map(UserResponse::from)
                .orElseThrow(() -> new NotFoundException("No user profile for this account"));
    }

    /** Premier passage d'un compte inscrit via Keycloak : crée son profil CLIENT. */
    public UserResponse findOrCreateClient(String email, String name) {
        return repo.findByEmailIgnoreCase(email).map(UserResponse::from).orElseGet(() -> {
            AppUser u = new AppUser();
            u.setEmail(email.toLowerCase());
            u.setFullName(name == null || name.isBlank() ? email : name);
            u.setRole(tn.esprit.awd.user.entity.Role.CLIENT);
            return UserResponse.from(repo.save(u));
        });
    }

    public UserResponse updateMine(String email, String fullName, String phone, String city) {
        AppUser u = repo.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new NotFoundException("No user profile for this account"));
        if (fullName != null && !fullName.isBlank()) u.setFullName(fullName);
        u.setPhone(phone);
        u.setCity(city);
        return UserResponse.from(u);
    }

    public UserResponse create(UserRequest r) {
        if (repo.existsByEmail(r.email())) throw new ConflictException("Email " + r.email() + " already used");
        AppUser u = new AppUser();
        apply(u, r);
        return UserResponse.from(repo.save(u));
    }

    public UserResponse update(Long id, UserRequest r) {
        AppUser u = find(id);
        if (!u.getEmail().equalsIgnoreCase(r.email()) && repo.existsByEmail(r.email()))
            throw new ConflictException("Email " + r.email() + " already used");
        apply(u, r);
        return UserResponse.from(u);
    }

    public UserResponse setActive(Long id, boolean active) {
        AppUser u = find(id);
        u.setActive(active);
        return UserResponse.from(u);
    }

    public void delete(Long id) { repo.delete(find(id)); }

    private AppUser find(Long id) { return repo.findById(id).orElseThrow(() -> new NotFoundException("User with id " + id + " not found")); }

    private void apply(AppUser u, UserRequest r) {
        u.setFullName(r.fullName()); u.setEmail(r.email()); u.setPhone(r.phone()); u.setCity(r.city()); u.setRole(r.role());
    }
}
