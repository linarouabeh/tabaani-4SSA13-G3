package tn.esprit.awd.vehiclerental.client;

import feign.FeignException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tn.esprit.awd.vehiclerental.exception.BadRequestException;
import tn.esprit.awd.vehiclerental.exception.ServiceUnavailableException;

/** Appels synchrones vers USER-SERVICE. 404 → 400, panne → 503. */
@Component
@ConditionalOnProperty(name = "tabaani.integration.enabled", havingValue = "true")
class FeignCustomerVerifier implements CustomerVerifier {

    private final UserClient users;

    FeignCustomerVerifier(UserClient users) { this.users = users; }

    @Override
    public void assertCustomer(Long customerId) {
        UserClient.UserDto u = fetch(customerId, "Customer");
        if (!u.active()) throw new BadRequestException("Customer " + customerId + " is disabled");
        if (!"CLIENT".equalsIgnoreCase(u.role()))
            throw new BadRequestException("User " + customerId + " is not a CLIENT (role=" + u.role() + ")");
    }

    @Override
    public void assertOwner(Long ownerId) {
        UserClient.UserDto u = fetch(ownerId, "Owner");
        if (!u.active()) throw new BadRequestException("Owner " + ownerId + " is disabled");
        if (!"PROPRIETAIRE".equalsIgnoreCase(u.role()))
            throw new BadRequestException("User " + ownerId + " is not a PROPRIETAIRE (role=" + u.role() + ")");
    }

    @Override
    public UserClient.UserDto findUser(Long userId) {
        return fetch(userId, "User");
    }

    private UserClient.UserDto fetch(Long id, String label) {
        try {
            return users.getUser(id);
        } catch (FeignException.NotFound e) {
            throw new BadRequestException(label + " " + id + " does not exist");
        } catch (FeignException e) {
            throw new ServiceUnavailableException("USER-SERVICE error (" + e.status() + ")");
        } catch (RuntimeException e) {
            if (e instanceof BadRequestException b) throw b;
            if (e instanceof ServiceUnavailableException s) throw s;
            throw new ServiceUnavailableException("USER-SERVICE is unavailable");
        }
    }
}
