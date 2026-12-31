package tn.esprit.marketplace.client;

public record UserDto(Long id, String firstName, String lastName, String email,
                      String role, String status, Boolean studentVerified) {}
