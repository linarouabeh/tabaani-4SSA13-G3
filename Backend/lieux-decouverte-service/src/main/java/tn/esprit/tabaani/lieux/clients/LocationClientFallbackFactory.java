package tn.esprit.tabaani.lieux.clients;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import tn.esprit.tabaani.lieux.dto.DevisLocationDto;
import tn.esprit.tabaani.lieux.dto.LocationDistanteDto;
import tn.esprit.tabaani.lieux.dto.VehiculeDisponibleDto;
import tn.esprit.tabaani.lieux.dto.VehiculeDistantDto;
import tn.esprit.tabaani.lieux.exceptions.LocationIndisponibleException;

import java.time.LocalDateTime;
import java.util.List;

@Component
public class LocationClientFallbackFactory
        implements FallbackFactory<LocationClient> {

    private static final Logger log =
            LoggerFactory.getLogger(LocationClientFallbackFactory.class);

    @Override
    public LocationClient create(Throwable cause) {

        log.warn(
                "Fallback Location activé : {}",
                cause.getMessage()
        );

        return new LocationClient() {

            @Override
            public LocationDistanteDto trouverLocation(Long id) {
                throw indisponible(cause);
            }

            @Override
            public VehiculeDistantDto trouverVehicule(Long id) {
                throw indisponible(cause);
            }

            @Override
            public List<VehiculeDisponibleDto> rechercherVehiculesDisponibles(
                    String city,
                    String status,
                    LocalDateTime from,
                    LocalDateTime to
            ) {
                throw indisponible(cause);
            }

            @Override
            public DevisLocationDto obtenirDevis(
                    Long id,
                    LocalDateTime from,
                    LocalDateTime to
            ) {
                throw indisponible(cause);
            }
        };
    }

    private static LocationIndisponibleException indisponible(
            Throwable cause
    ) {
        return new LocationIndisponibleException(
                "Service Location indisponible.",
                cause
        );
    }
}