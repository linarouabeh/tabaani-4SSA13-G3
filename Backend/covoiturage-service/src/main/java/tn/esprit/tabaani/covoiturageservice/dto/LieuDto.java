package tn.esprit.tabaani.covoiturageservice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record LieuDto(
        Long id,
        String nom,
        String adresse,
        String description,
        Double latitude,
        Double longitude,
        CategorieDto categorie,
        List<TagDto> tags
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CategorieDto(
            Long id,
            String nom,
            String description
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TagDto(
            Long id,
            String nom
    ) {
    }
}