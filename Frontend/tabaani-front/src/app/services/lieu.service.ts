import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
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
  Tag
} from '../models/lieu';
import { OptimisationTransportRequest, OptimisationTransportResponse } from '../models/transport';

/**
 * Appelle le microservice Lieux & Decouverte (port 8080) a travers le proxy de dev.
 * Les prefixes /api/lieux, /api/categories et /api/tags sont rediriges vers 8080.
 * Configuration provisoire pour le dev local.
 */
@Injectable({ providedIn: 'root' })
export class LieuService {

  private http = inject(HttpClient);

  /* ---------- Lieux ---------- */

  listerLieux(): Observable<Lieu[]> {
    return this.http.get<Lieu[]>('/api/lieux');
  }

  lieuParId(id: number): Observable<Lieu> {
    return this.http.get<Lieu>(`/api/lieux/${id}`);
  }

  creerLieu(payload: LieuPayload): Observable<Lieu> {
    return this.http.post<Lieu>('/api/lieux', this.corpsLieu(payload));
  }

  /** PUT complet : le Backend remplace tous les champs, y compris la liste des tags. */
  modifierLieu(id: number, payload: LieuPayload): Observable<Lieu> {
    return this.http.put<Lieu>(`/api/lieux/${id}`, this.corpsLieu(payload));
  }

  supprimerLieu(id: number): Observable<void> {
    return this.http.delete<void>(`/api/lieux/${id}`);
  }

  /** Le Backend attend {"categorie":{"id":...}} et {"tags":[{"id":...}]}. */
  private corpsLieu(payload: LieuPayload) {
    return {
      nom: payload.nom,
      description: payload.description,
      adresse: payload.adresse,
      latitude: payload.latitude,
      longitude: payload.longitude,
      categorie: { id: payload.categorieId },
      tags: payload.tagIds.map(id => ({ id }))
    };
  }

  /* ---------- Categories ---------- */

  listerCategories(): Observable<Categorie[]> {
    return this.http.get<Categorie[]>('/api/categories');
  }

  creerCategorie(payload: CategorieCreate): Observable<Categorie> {
    return this.http.post<Categorie>('/api/categories', payload);
  }

  modifierCategorie(id: number, payload: CategorieCreate): Observable<Categorie> {
    return this.http.put<Categorie>(`/api/categories/${id}`, payload);
  }

  supprimerCategorie(id: number): Observable<void> {
    return this.http.delete<void>(`/api/categories/${id}`);
  }

  /* ---------- Tags ---------- */

  listerTags(): Observable<Tag[]> {
    return this.http.get<Tag[]>('/api/tags');
  }

  creerTag(nom: string): Observable<Tag> {
    return this.http.post<Tag>('/api/tags', { nom });
  }

  modifierTag(id: number, nom: string): Observable<Tag> {
    return this.http.put<Tag>(`/api/tags/${id}`, { nom });
  }

  supprimerTag(id: number): Observable<void> {
    return this.http.delete<void>(`/api/tags/${id}`);
  }

  /* ---------- Photos d'un lieu ---------- */

  listerPhotos(lieuId: number): Observable<Photo[]> {
    return this.http.get<Photo[]>(`/api/lieux/${lieuId}/photos`);
  }

  ajouterPhoto(lieuId: number, payload: PhotoPayload): Observable<Photo> {
    return this.http.post<Photo>(`/api/lieux/${lieuId}/photos`, payload);
  }

  modifierPhoto(lieuId: number, id: number, payload: PhotoPayload): Observable<Photo> {
    return this.http.put<Photo>(`/api/lieux/${lieuId}/photos/${id}`, payload);
  }

  supprimerPhoto(lieuId: number, id: number): Observable<void> {
    return this.http.delete<void>(`/api/lieux/${lieuId}/photos/${id}`);
  }

  /* ---------- Avis d'un lieu ---------- */

  listerAvis(lieuId: number): Observable<Avis[]> {
    return this.http.get<Avis[]>(`/api/lieux/${lieuId}/avis`);
  }

  ajouterAvis(lieuId: number, payload: AvisCreate): Observable<Avis> {
    return this.http.post<Avis>(`/api/lieux/${lieuId}/avis`, payload);
  }

  modifierAvis(lieuId: number, id: number, payload: AvisModification): Observable<Avis> {
    return this.http.put<Avis>(`/api/lieux/${lieuId}/avis/${id}`, payload);
  }

  supprimerAvis(lieuId: number, id: number): Observable<void> {
    return this.http.delete<void>(`/api/lieux/${lieuId}/avis/${id}`);
  }

  /* ---------- Optimisation du transport ---------- */

  /** Le Backend interroge Covoiturage et Location, puis compare les offres. */
  optimiserTransport(lieuId: number, demande: OptimisationTransportRequest): Observable<OptimisationTransportResponse> {
    return this.http.post<OptimisationTransportResponse>(`/api/lieux/${lieuId}/optimisation-transport`, demande);
  }
}
