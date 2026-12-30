package tn.esprit.awd.user.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.esprit.awd.user.entity.AppUser;
import tn.esprit.awd.user.entity.Role;
import tn.esprit.awd.user.repository.UserRepository;

/** Ids 1-2 = propriétaires (ownerId des véhicules), 3 = agent, 4 = admin, 5-6 = clients (customerId des tests). */
@Configuration
public class DataSeeder {

    @Bean
    CommandLineRunner seedUsers(UserRepository repo) {
        return args -> {
            if (repo.count() > 0) return;
            repo.save(u("Sami Ben Salah", "sami.proprio@tabaani.tn", "Tunis", Role.PROPRIETAIRE));
            repo.save(u("Leila Trabelsi", "leila.proprio@tabaani.tn", "Sousse", Role.PROPRIETAIRE));
            repo.save(u("Karim Agent", "karim.agent@tabaani.tn", "Tunis", Role.AGENT));
            repo.save(u("Admin Tabaani", "admin@tabaani.tn", "Tunis", Role.ADMIN));
            repo.save(u("Mohamed Gharsa", "mohamed.client@tabaani.tn", "Tunis", Role.CLIENT));
            repo.save(u("Ines Mansour", "ines.client@tabaani.tn", "Sfax", Role.CLIENT));
        };
    }

    private AppUser u(String name, String email, String city, Role role) {
        AppUser x = new AppUser();
        x.setFullName(name); x.setEmail(email); x.setCity(city); x.setRole(role);
        return x;
    }
}
