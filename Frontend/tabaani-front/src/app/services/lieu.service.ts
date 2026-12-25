import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

// Modèles de gestion des lieux
import {
  Avis,
  AvisCreate,
  AvisModification,
  Categorie,
  CategorieCreate,
  Lieu,
  LieuPayload,
  Photo,
  PhotoPayload,
  Tag,
} from '../models/lieu';

// F1 - Compatibilité d'itinéraire
import {
  CompatibiliteItineraireRequest,
  CompatibiliteItineraireResponse,
} from '../models/compatibilite-itineraire';

// F2 - Recommandation de matériel
import {
  RecommandationMaterielRequest,
  RecommandationMaterielResponse,
} from '../models/recommandation-materiel';

// F3 - Optimisation du transport
import { OptimisationTransportRequest, OptimisationTransportResponse } from '../models/transport';

// F4 - Gestion des fermetures temporaires
import {
  FermetureLieuRequest,
  FermetureLieuResponse,
  DisponibiliteLieuResponse,
} from '../models/fermeture-lieu';

// F4 - Remplacement intelligent d'un lieu
import { RemplacementLieuRequest, RemplacementLieuResponse } from '../models/remplacement-lieu';

/**
 * Service Angular du microservice Lieux & Découverte.
 * Les requêtes HTTP passent par le proxy Angular
 * puis par l'API Gateway sur le port 8888.
 */

@Injectable({
  providedIn: 'root',
})
export class LieuService {
  private readonly http = inject(HttpClient);

  // ==========================================
  // URL des API
  // ==========================================

  private readonly lieuxUrl = '/api/lieux';
  private readonly categoriesUrl = '/api/categories';
  private readonly tagsUrl = '/api/tags';

  // ==========================================
  // Gestion des lieux
  // ==========================================

  listerLieux(): Observable<Lieu[]> {
    return this.http.get<Lieu[]>(this.lieuxUrl);
  }

  lieuParId(id: number): Observable<Lieu> {
    return this.http.get<Lieu>(`${this.lieuxUrl}/${id}`);
  }

  creerLieu(payload: LieuPayload): Observable<Lieu> {
    return this.http.post<Lieu>(this.lieuxUrl, this.corpsLieu(payload));
  }

  modifierLieu(id: number, payload: LieuPayload): Observable<Lieu> {
    return this.http.put<Lieu>(`${this.lieuxUrl}/${id}`, this.corpsLieu(payload));
  }

  // ==========================================
  // F5 - Suppression d'un lieu
  // Communication asynchrone RabbitMQ
  // Publication gérée par le backend
  // ==========================================

  supprimerLieu(id: number): Observable<void> {
    return this.http.delete<void>(`${this.lieuxUrl}/${id}`);
  }

  // ==========================================
  // Construction du corps de la requête
  // ==========================================

  private corpsLieu(payload: LieuPayload) {
    return {
      nom: payload.nom,
      description: payload.description,
      adresse: payload.adresse,
      latitude: payload.latitude,
      longitude: payload.longitude,

      categorie: {
        id: payload.categorieId,
      },

      tags: payload.tagIds.map((id) => ({ id })),
    };
  }

  // ==========================================
  // Gestion des catégories
  // ==========================================

  listerCategories(): Observable<Categorie[]> {
    return this.http.get<Categorie[]>(this.categoriesUrl);
  }

  creerCategorie(payload: CategorieCreate): Observable<Categorie> {
    return this.http.post<Categorie>(this.categoriesUrl, payload);
  }

  modifierCategorie(id: number, payload: CategorieCreate): Observable<Categorie> {
    return this.http.put<Categorie>(`${this.categoriesUrl}/${id}`, payload);
  }

  supprimerCategorie(id: number): Observable<void> {
    return this.http.delete<void>(`${this.categoriesUrl}/${id}`);
  }

  // ==========================================
  // Gestion des tags
  // ==========================================

  listerTags(): Observable<Tag[]> {
    return this.http.get<Tag[]>(this.tagsUrl);
  }

  creerTag(nom: string): Observable<Tag> {
    return this.http.post<Tag>(this.tagsUrl, { nom });
  }

  modifierTag(id: number, nom: string): Observable<Tag> {
    return this.http.put<Tag>(`${this.tagsUrl}/${id}`, { nom });
  }

  supprimerTag(id: number): Observable<void> {
    return this.http.delete<void>(`${this.tagsUrl}/${id}`);
  }

  // ==========================================
  // Gestion des photos
  // ==========================================

  listerPhotos(lieuId: number): Observable<Photo[]> {
    return this.http.get<Photo[]>(`${this.lieuxUrl}/${lieuId}/photos`);
  }

  ajouterPhoto(lieuId: number, payload: PhotoPayload): Observable<Photo> {
    return this.http.post<Photo>(`${this.lieuxUrl}/${lieuId}/photos`, payload);
  }

  modifierPhoto(lieuId: number, id: number, payload: PhotoPayload): Observable<Photo> {
    return this.http.put<Photo>(`${this.lieuxUrl}/${lieuId}/photos/${id}`, payload);
  }

  supprimerPhoto(lieuId: number, id: number): Observable<void> {
    return this.http.delete<void>(`${this.lieuxUrl}/${lieuId}/photos/${id}`);
  }

  // ==========================================
  // Gestion des avis
  // ==========================================

  listerAvis(lieuId: number): Observable<Avis[]> {
    return this.http.get<Avis[]>(`${this.lieuxUrl}/${lieuId}/avis`);
  }

  ajouterAvis(lieuId: number, payload: AvisCreate): Observable<Avis> {
    return this.http.post<Avis>(`${this.lieuxUrl}/${lieuId}/avis`, payload);
  }

  modifierAvis(lieuId: number, id: number, payload: AvisModification): Observable<Avis> {
    return this.http.put<Avis>(`${this.lieuxUrl}/${lieuId}/avis/${id}`, payload);
  }

  supprimerAvis(lieuId: number, id: number): Observable<void> {
    return this.http.delete<void>(`${this.lieuxUrl}/${lieuId}/avis/${id}`);
  }

  // ==========================================
  // F1 - Compatibilité d'itinéraire
  // Communication synchrone avec Voyages
  // ==========================================

  /**
   * Vérifie si la visite d'un lieu est possible
   * entre deux étapes consécutives d'un voyage.
   */

  verifierCompatibiliteItineraire(
    lieuId: number,
    demande: CompatibiliteItineraireRequest,
  ): Observable<CompatibiliteItineraireResponse> {
    return this.http.post<CompatibiliteItineraireResponse>(
      `${this.lieuxUrl}/${lieuId}/compatibilite-itineraire`,
      demande,
    );
  }

  // ==========================================
  // F2 - Recommandation de matériel
  // Communication synchrone avec Marketplace
  // ==========================================

  /**
   * Recherche les articles disponibles selon
   * les dates, la quantité et le budget.
   */

  recommanderMateriel(
    lieuId: number,
    demande: RecommandationMaterielRequest,
  ): Observable<RecommandationMaterielResponse> {
    return this.http.post<RecommandationMaterielResponse>(
      `${this.lieuxUrl}/${lieuId}/recommandation-materiel`,
      demande,
    );
  }

  // ==========================================
  // F3 - Optimisation du transport
  // Communication avec Covoiturage et Location
  // ==========================================

  /**
   * Compare les offres de covoiturage et de location
   * selon le budget, les horaires et le groupe.
   */

  optimiserTransport(
    lieuId: number,
    demande: OptimisationTransportRequest,
  ): Observable<OptimisationTransportResponse> {
    return this.http.post<OptimisationTransportResponse>(
      `${this.lieuxUrl}/${lieuId}/optimisation-transport`,
      demande,
    );
  }

  // ==========================================
  // F4 - Gestion des fermetures temporaires
  // ==========================================

  /**
   * Déclare une fermeture temporaire d'un lieu.
   */

  ajouterFermeture(
    lieuId: number,
    demande: FermetureLieuRequest,
  ): Observable<FermetureLieuResponse> {
    return this.http.post<FermetureLieuResponse>(`${this.lieuxUrl}/${lieuId}/fermetures`, demande);
  }

  /**
   * Récupère la liste des fermetures
   * enregistrées pour un lieu.
   */

  listerFermetures(lieuId: number): Observable<FermetureLieuResponse[]> {
    return this.http.get<FermetureLieuResponse[]>(`${this.lieuxUrl}/${lieuId}/fermetures`);
  }

  /**
   * Vérifie la disponibilité d'un lieu
   * entre deux dates et heures.
   */

  verifierDisponibilite(
    lieuId: number,
    debut: string,
    fin: string,
  ): Observable<DisponibiliteLieuResponse> {
    return this.http.get<DisponibiliteLieuResponse>(`${this.lieuxUrl}/${lieuId}/disponibilite`, {
      params: {
        debut,
        fin,
      },
    });
  }

  /**
   * Supprime une fermeture temporaire existante.
   */

  supprimerFermeture(lieuId: number, fermetureId: number): Observable<void> {
    return this.http.delete<void>(`${this.lieuxUrl}/${lieuId}/fermetures/${fermetureId}`);
  }

  // ==========================================
  // F4 - Remplacement intelligent d'un lieu
  // Communication avec Voyages et Covoiturage
  // ==========================================

  /**
   * Recherche les lieux de remplacement disponibles.
   *
   * Le backend prend en charge :
   * - La vérification de la fermeture.
   * - La récupération des étapes du voyage.
   * - La recherche des lieux similaires.
   * - La recherche des covoiturages.
   * - Le calcul des distances géographiques.
   * - La vérification du budget.
   * - Le classement des alternatives.
   */

  rechercherRemplacement(
    lieuId: number,
    demande: RemplacementLieuRequest,
  ): Observable<RemplacementLieuResponse> {
    return this.http.post<RemplacementLieuResponse>(
      `${this.lieuxUrl}/${lieuId}/remplacement`,
      demande,
    );
  }
}
