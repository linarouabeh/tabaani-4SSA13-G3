
package tn.esprit.tabaani.lieux.services;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.tabaani.lieux.dto.LieuSupprimeEvent;
import tn.esprit.tabaani.lieux.entities.Categorie;
import tn.esprit.tabaani.lieux.entities.Lieu;
import tn.esprit.tabaani.lieux.entities.Tag;

import tn.esprit.tabaani.lieux.repositories.LieuRepository;
import tn.esprit.tabaani.lieux.repositories.CategorieRepository;
import tn.esprit.tabaani.lieux.repositories.TagRepository;
import tn.esprit.tabaani.lieux.repositories.AvisRepository;
import tn.esprit.tabaani.lieux.repositories.PhotoRepository;
import tn.esprit.tabaani.lieux.repositories.FermetureLieuRepository;
import tn.esprit.tabaani.lieux.repositories.VisitePlanifieeRepository;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class LieuService implements ILieuService {

    private final LieuRepository lieuRepository;
    private final CategorieRepository categorieRepository;
    private final TagRepository tagRepository;

    private final AvisRepository avisRepository;
    private final PhotoRepository photoRepository;
    private final FermetureLieuRepository fermetureLieuRepository;
    private final VisitePlanifieeRepository visitePlanifieeRepository;

    private final ApplicationEventPublisher eventPublisher;

    public LieuService(
            LieuRepository lieuRepository,
            CategorieRepository categorieRepository,
            TagRepository tagRepository,
            ApplicationEventPublisher eventPublisher,
            AvisRepository avisRepository,
            PhotoRepository photoRepository,
            FermetureLieuRepository fermetureLieuRepository,
            VisitePlanifieeRepository visitePlanifieeRepository
    ) {
        this.lieuRepository = lieuRepository;
        this.categorieRepository = categorieRepository;
        this.tagRepository = tagRepository;
        this.eventPublisher = eventPublisher;
        this.avisRepository = avisRepository;
        this.photoRepository = photoRepository;
        this.fermetureLieuRepository = fermetureLieuRepository;
        this.visitePlanifieeRepository = visitePlanifieeRepository;
    }

    // ==========================================
    // Ajouter un lieu
    // ==========================================

    @Override
    public Lieu ajouterLieu(Lieu lieu) {

        lieu.setId(null);

        associerCategorieEtTags(lieu);

        return lieuRepository.save(lieu);
    }

    // ==========================================
    // Afficher tous les lieux
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public List<Lieu> afficherLieux() {

        return lieuRepository.findAll();
    }

    // ==========================================
    // Afficher un lieu par identifiant
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public Lieu afficherLieuParId(Long id) {

        return lieuRepository.findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Lieu introuvable : " + id
                        )
                );
    }

    // ==========================================
    // Modifier un lieu
    // ==========================================

    @Override
    public Lieu modifierLieu(Long id, Lieu lieu) {

        Lieu lieuExistant = afficherLieuParId(id);

        associerCategorieEtTags(lieu);

        lieuExistant.setNom(lieu.getNom());
        lieuExistant.setDescription(lieu.getDescription());
        lieuExistant.setAdresse(lieu.getAdresse());
        lieuExistant.setLatitude(lieu.getLatitude());
        lieuExistant.setLongitude(lieu.getLongitude());
        lieuExistant.setCategorie(lieu.getCategorie());
        lieuExistant.setTags(lieu.getTags());

        return lieuRepository.save(lieuExistant);
    }

    // ==========================================
    // Suppression sécurisée d'un lieu
    // Communication asynchrone RabbitMQ
    // ==========================================

    @Override
    public void supprimerLieu(Long id) {

        // 1. Vérifier que le lieu existe

        Lieu lieu = afficherLieuParId(id);

        // 2. Vérifier les données associées

        if (avisRepository.existsByLieu_Id(id)
                || photoRepository.existsByLieu_Id(id)
                || fermetureLieuRepository.existsByLieu_Id(id)
                || visitePlanifieeRepository.existsByLieu_Id(id)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Impossible de supprimer ce lieu : "
                            + "des données lui sont associées."
            );
        }

        // 3. Construire l'événement de suppression

        LieuSupprimeEvent evenement =
                new LieuSupprimeEvent(
                        UUID.randomUUID().toString(),
                        "LIEU_SUPPRIME",
                        lieu.getId(),
                        lieu.getNom()
                );

        // 4. Supprimer le lieu dans PostgreSQL

        try {

            lieuRepository.delete(lieu);
            lieuRepository.flush();

        } catch (DataIntegrityViolationException e) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Impossible de supprimer ce lieu : "
                            + "une contrainte d'intégrité "
                            + "empêche sa suppression.",
                    e
            );
        }

        // 5. Publier l'événement Spring.
        // LieuProducer enverra le message RabbitMQ
        // uniquement après validation de la transaction.

        eventPublisher.publishEvent(evenement);
    }

    // ==========================================
    // Association des catégories et des tags
    // ==========================================

    private void associerCategorieEtTags(Lieu lieu) {

        // Vérifier la présence de la catégorie

        if (lieu.getCategorie() == null
                || lieu.getCategorie().getId() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "L'identifiant de la catégorie est obligatoire"
            );
        }

        Long categorieId = lieu.getCategorie().getId();

        Categorie categorie =
                categorieRepository.findById(categorieId)
                        .orElseThrow(() ->
                                new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Catégorie introuvable : "
                                                + categorieId
                                )
                        );

        lieu.setCategorie(categorie);

        // Vérifier les tags

        Set<Tag> tagsExistants = new HashSet<>();

        if (lieu.getTags() != null) {

            for (Tag tag : lieu.getTags()) {

                if (tag == null || tag.getId() == null) {

                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Chaque tag doit avoir un identifiant"
                    );
                }

                Tag tagExistant =
                        tagRepository.findById(tag.getId())
                                .orElseThrow(() ->
                                        new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Tag introuvable : "
                                                        + tag.getId()
                                        )
                                );

                tagsExistants.add(tagExistant);
            }
        }

        lieu.setTags(tagsExistants);
    }
}
