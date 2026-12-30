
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

@Injectable({ providedIn: 'root' })
export class LieuService {

  private http = inject(HttpClient);

  /* ---------- Lieux ---------- */

  listerLieux(): Observable<Lieu[]> {
    return this.http.get<Lieu[]>('/lieux/api/lieux');
  }

  lieuParId(id: number): Observable<Lieu> {
    return this.http.get<Lieu>(`/lieux/api/lieux/${id}`);
  }

  creerLieu(payload: LieuPayload): Observable<Lieu> {
    return this.http.post<Lieu>('/lieux/api/lieux', this.corpsLieu(payload));
  }

  modifierLieu(id: number, payload: LieuPayload): Observable<Lieu> {
    return this.http.put<Lieu>(`/lieux/api/lieux/${id}`, this.corpsLieu(payload));
  }

  supprimerLieu(id: number): Observable<void> {
    return this.http.delete<void>(`/lieux/api/lieux/${id}`);
  }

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
    return this.http.get<Categorie[]>('/lieux/api/categories');
  }

  creerCategorie(payload: CategorieCreate): Observable<Categorie> {
    return this.http.post<Categorie>('/lieux/api/categories', payload);
  }

  modifierCategorie(id: number, payload: CategorieCreate): Observable<Categorie> {
    return this.http.put<Categorie>(`/lieux/api/categories/${id}`, payload);
  }

  supprimerCategorie(id: number): Observable<void> {
    return this.http.delete<void>(`/lieux/api/categories/${id}`);
  }

  /* ---------- Tags ---------- */

  listerTags(): Observable<Tag[]> {
    return this.http.get<Tag[]>('/lieux/api/tags');
  }

  creerTag(nom: string): Observable<Tag> {
    return this.http.post<Tag>('/lieux/api/tags', { nom });
  }

  modifierTag(id: number, nom: string): Observable<Tag> {
    return this.http.put<Tag>(`/lieux/api/tags/${id}`, { nom });
  }

  supprimerTag(id: number): Observable<void> {
    return this.http.delete<void>(`/lieux/api/tags/${id}`);
  }

  /* ---------- Photos ---------- */

  listerPhotos(lieuId: number): Observable<Photo[]> {
    return this.http.get<Photo[]>(`/lieux/api/lieux/${lieuId}/photos`);
  }

  ajouterPhoto(lieuId: number, payload: PhotoPayload): Observable<Photo> {
    return this.http.post<Photo>(`/lieux/api/lieux/${lieuId}/photos`, payload);
  }

  modifierPhoto(lieuId: number, id: number, payload: PhotoPayload): Observable<Photo> {
    return this.http.put<Photo>(`/lieux/api/lieux/${lieuId}/photos/${id}`, payload);
  }

  supprimerPhoto(lieuId: number, id: number): Observable<void> {
    return this.http.delete<void>(`/lieux/api/lieux/${lieuId}/photos/${id}`);
  }

  /* ---------- Avis ---------- */

  listerAvis(lieuId: number): Observable<Avis[]> {
    return this.http.get<Avis[]>(`/lieux/api/lieux/${lieuId}/avis`);
  }

  ajouterAvis(lieuId: number, payload: AvisCreate): Observable<Avis> {
    return this.http.post<Avis>(`/lieux/api/lieux/${lieuId}/avis`, payload);
  }

  modifierAvis(lieuId: number, id: number, payload: AvisModification): Observable<Avis> {
    return this.http.put<Avis>(`/lieux/api/lieux/${lieuId}/avis/${id}`, payload);
  }

  supprimerAvis(lieuId: number, id: number): Observable<void> {
    return this.http.delete<void>(`/lieux/api/lieux/${lieuId}/avis/${id}`);
  }

  /* ---------- Optimisation du transport ---------- */

  optimiserTransport(
    lieuId: number,
    demande: OptimisationTransportRequest
  ): Observable<OptimisationTransportResponse> {
    return this.http.post<OptimisationTransportResponse>(
      `/lieux/api/lieux/${lieuId}/optimisation-transport`,
      demande
    );
  }
}
