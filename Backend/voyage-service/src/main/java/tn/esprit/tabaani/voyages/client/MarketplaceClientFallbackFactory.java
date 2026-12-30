package tn.esprit.tabaani.voyages.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import tn.esprit.tabaani.voyages.client.dto.MaterielDto;

import java.math.BigDecimal;
import java.util.List;

/** Si Marketplace ne repond pas : materiel de demonstration. */
@Slf4j
@Component
public class MarketplaceClientFallbackFactory implements FallbackFactory<MarketplaceClient> {

    @Override
    public MarketplaceClient create(Throwable cause) {
        log.warn("Marketplace indisponible ({}) -> donnees de demonstration", cause.getMessage());
        return () -> List.of(
                materiel(1L,  "Tente 2 places",          "DESERT,MONTAGNE",              25, 2),
                materiel(2L,  "Sac de couchage",         "DESERT,MONTAGNE",              10, 1),
                materiel(3L,  "Lampe frontale",          "DESERT,MONTAGNE",               6, 1),
                materiel(4L,  "Cheche (protection sable)","DESERT",                       8, 1),
                materiel(5L,  "Parasol",                 "PLAGE",                        12, 4),
                materiel(6L,  "Glaciere",                "PLAGE",                        15, 6),
                materiel(7L,  "Chaussures de randonnee", "MONTAGNE,PARC",                18, 1),
                materiel(8L,  "Sac a dos 30L",           "MONTAGNE,PARC",                 9, 1),
                materiel(9L,  "Audioguide",              "MUSEE,SITE_HISTORIQUE,MEDINA",  5, 1),
                materiel(10L, "Trousse de secours",      "TOUS",                         20, 10)
        );
    }

    private static MaterielDto materiel(Long id, String nom, String terrain, int prix, int personnesParUnite) {
        MaterielDto m = new MaterielDto();
        m.setId(id);
        m.setNom(nom);
        m.setTerrain(terrain);
        m.setPrix(BigDecimal.valueOf(prix));
        m.setStock(50);
        m.setPersonnesParUnite(personnesParUnite);
        m.setDemo(true);
        return m;
    }
}
