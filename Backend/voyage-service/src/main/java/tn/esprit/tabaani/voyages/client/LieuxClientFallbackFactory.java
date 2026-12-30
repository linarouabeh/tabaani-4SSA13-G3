package tn.esprit.tabaani.voyages.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import tn.esprit.tabaani.voyages.client.dto.LieuDto;
import tn.esprit.tabaani.voyages.exception.ResourceNotFoundException;

import java.util.List;

/** Si Lieux ne repond pas : on renvoie des lieux de demonstration au lieu de planter. */
@Slf4j
@Component
public class LieuxClientFallbackFactory implements FallbackFactory<LieuxClient> {

    @Override
    public LieuxClient create(Throwable cause) {
        log.warn("Lieux indisponible ({}) -> donnees de demonstration", cause.getMessage());

        return new LieuxClient() {
            @Override
            public List<LieuDto> getAll() {
                return LieuxDemoData.lieux();
            }

            @Override
            public LieuDto getById(Long id) {
                return LieuxDemoData.lieux().stream()
                        .filter(l -> l.getId().equals(id))
                        .findFirst()
                        .orElseThrow(() -> new ResourceNotFoundException("Lieu introuvable : " + id));
            }
        };
    }
}