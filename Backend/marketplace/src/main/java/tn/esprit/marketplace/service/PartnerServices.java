package tn.esprit.marketplace.service;

import feign.FeignException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.marketplace.client.*;

import java.util.function.Supplier;

/** Un seul endroit pour appeler les autres microservices et traduire leurs erreurs. */
@Service
public class PartnerServices {
    private final UserClient userClient;
    private final TripClient tripClient;
    private final LieuClient lieuClient;

    public PartnerServices(UserClient userClient, TripClient tripClient, LieuClient lieuClient) {
        this.userClient = userClient;
        this.tripClient = tripClient;
        this.lieuClient = lieuClient;
    }

    private <T> T call(Supplier<T> action, String what) {
        try {
            return action.get();
        } catch (FeignException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, what + " introuvable");
        } catch (FeignException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Service indisponible : " + what);
        }
    }

    public UserDto user(Long id) {
        return call(() -> userClient.getUser(id), "Utilisateur " + id);
    }

    /** Utilisateur existant et non banni/suspendu. */
    public UserDto activeUser(Long id) {
        UserDto u = user(id);
        String s = u.status() == null ? "" : u.status().toUpperCase();
        if (s.equals("BANNED") || s.equals("SUSPENDED")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Utilisateur banni ou suspendu");
        }
        return u;
    }

    public TripDto trip(Long id) {
        return call(() -> tripClient.getTrip(id), "Voyage " + id);
    }

    public PlaceDto place(Long id) {
        return call(() -> lieuClient.getPlace(id), "Lieu " + id);
    }
}
