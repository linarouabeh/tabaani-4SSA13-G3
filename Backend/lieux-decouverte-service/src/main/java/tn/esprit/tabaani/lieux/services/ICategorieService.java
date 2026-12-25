package tn.esprit.tabaani.lieux.services;

import tn.esprit.tabaani.lieux.entities.Categorie;

import java.util.List;

public interface ICategorieService {

    Categorie ajouterCategorie(Categorie categorie);

    List<Categorie> afficherCategories();

    Categorie afficherCategorie(Long id);

    Categorie modifierCategorie(Long id, Categorie categorie);

    void supprimerCategorie(Long id);
}