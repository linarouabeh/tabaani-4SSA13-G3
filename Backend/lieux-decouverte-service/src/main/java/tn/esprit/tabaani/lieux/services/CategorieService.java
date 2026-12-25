package tn.esprit.tabaani.lieux.services;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.tabaani.lieux.entities.Categorie;
import tn.esprit.tabaani.lieux.repositories.CategorieRepository;
import tn.esprit.tabaani.lieux.repositories.LieuRepository;

import java.util.List;

@Service
@Transactional
public class CategorieService implements ICategorieService {

    private final CategorieRepository categorieRepository;
    private final LieuRepository lieuRepository;

    public CategorieService(
            CategorieRepository categorieRepository,
            LieuRepository lieuRepository
    ) {
        this.categorieRepository = categorieRepository;
        this.lieuRepository = lieuRepository;
    }

    // CREATE
    @Override
    public Categorie ajouterCategorie(Categorie categorie) {

        categorie.setId(null);

        return categorieRepository.save(categorie);
    }

    // READ ALL
    @Override
    @Transactional(readOnly = true)
    public List<Categorie> afficherCategories() {

        return categorieRepository.findAll();
    }

    // READ BY ID
    @Override
    @Transactional(readOnly = true)
    public Categorie afficherCategorie(Long id) {

        return trouverCategorie(id);
    }

    // UPDATE
    @Override
    public Categorie modifierCategorie(
            Long id,
            Categorie demande
    ) {

        Categorie categorie = trouverCategorie(id);

        categorie.setNom(demande.getNom());
        categorie.setDescription(demande.getDescription());

        return categorieRepository.save(categorie);
    }

    // DELETE
    @Override
    public void supprimerCategorie(Long id) {

        Categorie categorie = trouverCategorie(id);

        if (lieuRepository.existsByCategorie_Id(id)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cette catégorie est encore utilisée par un lieu."
            );
        }

        try {

            categorieRepository.delete(categorie);
            categorieRepository.flush();

        } catch (DataIntegrityViolationException e) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Impossible de supprimer cette catégorie : "
                            + "elle possède des dépendances.",
                    e
            );
        }
    }

    // Recherche interne
    private Categorie trouverCategorie(Long id) {

        return categorieRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Catégorie introuvable : " + id
                ));
    }
}