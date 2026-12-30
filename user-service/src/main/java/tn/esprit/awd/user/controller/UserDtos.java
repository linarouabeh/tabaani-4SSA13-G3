package tn.esprit.awd.user.controller;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import tn.esprit.awd.user.entity.AppUser;
import tn.esprit.awd.user.entity.Role;

public final class UserDtos {
    private UserDtos() {}

    public record UserRequest(@NotBlank String fullName, @NotBlank @Email String email,
                              String phone, String city, @NotNull Role role) {}

    public record UserResponse(Long id, String fullName, String email, String phone, String city, String role, boolean active) {
        public static UserResponse from(AppUser u) {
            return new UserResponse(u.getId(), u.getFullName(), u.getEmail(), u.getPhone(), u.getCity(), u.getRole().name(), u.isActive());
        }
    }
}
