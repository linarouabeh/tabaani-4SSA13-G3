package tn.esprit.awd.vehiclerental.client;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "tabaani.integration.enabled", havingValue = "false", matchIfMissing = true)
class NoopCustomerVerifier implements CustomerVerifier {
    @Override public void assertCustomer(Long customerId) { /* MS autonome */ }
    @Override public void assertOwner(Long ownerId) { /* MS autonome */ }
    @Override public UserClient.UserDto findUser(Long userId) { return null; }
}
