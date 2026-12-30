package tn.esprit.awd.vehiclerental.client;

/**
 * Vérifie clients / propriétaires auprès du MS Utilisateurs.
 * Deux implémentations : Noop (MS autonome) ou Feign (profil full).
 */
public interface CustomerVerifier {

    /** Locataire : doit exister, être actif, rôle CLIENT. */
    void assertCustomer(Long customerId);

    /** Propriétaire de véhicule : doit exister, être actif, rôle PROPRIETAIRE. */
    void assertOwner(Long ownerId);

    /** Retourne le profil utilisateur (pour le dossier location). Null si MS autonome. */
    UserClient.UserDto findUser(Long userId);

    /** @deprecated utiliser {@link #assertCustomer(Long)} */
    @Deprecated
    default void assertCustomerExists(Long customerId) {
        assertCustomer(customerId);
    }
}
