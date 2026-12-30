import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, map } from 'rxjs';
import {
  BudgetResponse, Etape, ItineraireResponse, KitResponse, LieuDisponible, Participation,
  SagaStatut, SurpriseRequest, SurpriseResponse, Voyage
} from '../models/voyage';

/**
 * Appelle le microservice Voyages.
 * '/api/...' est redirige par le proxy :
 *  - proxy.local.json   -> http://127.0.0.1:8081 (Docker, seul)
 *  - proxy.conf.json    -> Gateway du groupe (/voyages/api/...)
 */
@Injectable({ providedIn: 'root' })
export class VoyageService {
  private http = inject(HttpClient);
  private baseUrl = '/api/trips';

  // ----- Voyages -----

  getAll(): Observable<Voyage[]> {
    return this.http.get<Voyage[]>(this.baseUrl);
  }

  getById(id: number): Observable<Voyage> {
    return this.http.get<Voyage>(`${this.baseUrl}/${id}`);
  }

  /** Voyages organises par un utilisateur. */
  getMesVoyages(organisateurId: number): Observable<Voyage[]> {
    return this.getAll().pipe(map(vs => vs.filter(v => v.organisateurId === organisateurId)));
  }

  /** Voyages ou l'utilisateur est inscrit (ou en liste d'attente). */
  getMesInscriptions(utilisateurId: number): Observable<Voyage[]> {
    return this.getAll().pipe(map(vs => vs.filter(v =>
      (v.participations ?? []).some(p => p.utilisateurId === utilisateurId && p.statut !== 'ANNULE'))));
  }

    /** Creation d'un voyage (statut BROUILLON cote backend). */
  creerVoyage(data: Partial<Voyage>): Observable<Voyage> {
    return this.http.post<Voyage>(this.baseUrl, data);
  }

  ajouterEtape(voyageId: number, etape: Partial<Etape>): Observable<Etape> {
    return this.http.post<Etape>(`${this.baseUrl}/${voyageId}/etapes`, etape);
  }

  /** Lieux du microservice Lieux, recuperes par Voyages via OpenFeign. */
  getLieuxDisponibles(): Observable<LieuDisponible[]> {
    return this.http.get<LieuDisponible[]>(`${this.baseUrl}/lieux-disponibles`);
  }

  // ----- Participations -----

  inscrire(voyageId: number, utilisateurId: number): Observable<Participation> {
    return this.http.post<Participation>(`${this.baseUrl}/${voyageId}/participants`, { utilisateurId });
  }

  getParticipants(voyageId: number): Observable<Participation[]> {
    return this.http.get<Participation[]>(`${this.baseUrl}/${voyageId}/participants`);
  }

  confirmer(voyageId: number, participationId: number): Observable<Participation> {
    return this.http.patch<Participation>(`${this.baseUrl}/${voyageId}/participants/${participationId}/confirmer`, {});
  }

  annulerParticipation(voyageId: number, participationId: number): Observable<Participation> {
    return this.http.patch<Participation>(`${this.baseUrl}/${voyageId}/participants/${participationId}/annuler`, {});
  }

  // ----- F1 a F4 (OpenFeign) -----

  optimiserItineraire(voyageId: number, appliquer: boolean): Observable<ItineraireResponse> {
    const params = new HttpParams().set('appliquer', appliquer);
    return this.http.post<ItineraireResponse>(`${this.baseUrl}/${voyageId}/itineraire/optimiser`, {}, { params });
  }

  genererSurprise(req: SurpriseRequest): Observable<SurpriseResponse> {
    return this.http.post<SurpriseResponse>(`${this.baseUrl}/surprise`, req);
  }

  simulerBudget(voyageId: number, participants?: number): Observable<BudgetResponse> {
    let params = new HttpParams();
    if (participants) params = params.set('participants', participants);
    return this.http.get<BudgetResponse>(`${this.baseUrl}/${voyageId}/budget`, { params });
  }

  getKit(voyageId: number, participants?: number): Observable<KitResponse> {
    let params = new HttpParams();
    if (participants) params = params.set('participants', participants);
    return this.http.get<KitResponse>(`${this.baseUrl}/${voyageId}/kit`, { params });
  }

  // ----- F7 (RabbitMQ, saga) -----

  annulerAvecSaga(voyageId: number): Observable<SagaStatut> {
    return this.http.post<SagaStatut>(`${this.baseUrl}/${voyageId}/annulation-saga`, {});
  }

  getStatutSaga(voyageId: number): Observable<SagaStatut> {
    return this.http.get<SagaStatut>(`${this.baseUrl}/${voyageId}/annulation-saga`);
  }
}