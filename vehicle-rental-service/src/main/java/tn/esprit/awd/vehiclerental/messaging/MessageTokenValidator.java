package tn.esprit.awd.vehiclerental.messaging;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;

/** Vérifie le jeton reçu avec un message RabbitMQ (signature, expiration, iss). */
@Component
public class MessageTokenValidator {
    private final boolean enabled;
    private final ObjectProvider<JwtDecoder> decoder;

    public MessageTokenValidator(@Value("${tabaani.security.enabled:false}") boolean enabled,
                                 ObjectProvider<JwtDecoder> decoder) {
        this.enabled = enabled;
        this.decoder = decoder;
    }

    private static String lire(Object raw) {
        if (raw instanceof java.io.InputStream in) {
            try {
                in.mark(Integer.MAX_VALUE);
                byte[] b = in.readAllBytes();
                in.reset();
                return new String(b, java.nio.charset.StandardCharsets.UTF_8);
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }
        return raw == null ? null : raw.toString();
    }

    public void check(Object raw) { String token = lire(raw);
        if (!enabled) return;
        if (token == null) throw new AmqpRejectAndDontRequeueException("Message sans jeton");
        try {
            decoder.getObject().decode(token);
        } catch (JwtException e) {
            throw new AmqpRejectAndDontRequeueException("Jeton invalide", e);
        }
    }
}
