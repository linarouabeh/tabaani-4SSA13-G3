package tn.esprit.tabaani.lieux.clients;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import tn.esprit.tabaani.lieux.dto.TrajetDisponibleDto;
import tn.esprit.tabaani.lieux.exceptions.CovoiturageIndisponibleException;

import java.time.LocalDateTime;
import java.util.List;

@Component
public class CovoiturageClientFallbackFactory
        implements FallbackFactory<CovoiturageClient> {

    private static final Logger log =
            LoggerFactory.getLogger(CovoiturageClientFallbackFactory.class);

    @Override
    public CovoiturageClient create(Throwable cause) {

        log.warn(
                "Fallback Covoiturage activé : {}",
                cause.getMessage()
        );

        return new CovoiturageClient() {

            @Override
            public List<TrajetDisponibleDto> rechercherTrajetsDisponibles(
                    String depart,
                    String destination,
                    LocalDateTime departMin,
                    LocalDateTime arriveeMax
            ) {

                throw new CovoiturageIndisponibleException(
                        "Service Covoiturage indisponible.",
                        cause
                );
            }
        };
    }
}