import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  Conducteur,
  EvaluationCreate,
  EvaluationTrajet,
  PointRendezVous,
  ReservationCreate,
  ReservationTrajet,
  StatutReservation,
  Trajet,
  TrajetCreate
} from '../models/covoiturage';

/**
 * Appelle le microservice Covoiturage (port 8082) a travers le proxy de dev.
 * Les prefixes /api/trajets, /api/reservations, /api/evaluations et
 * /api/conducteurs sont rediriges vers 8082 ; le reste de /api (Voyages)
 * reste redirige vers 8081. Configuration provisoire pour le dev local.
 */
@Injectable({ providedIn: 'root' })
export class CovoiturageService {

  private http = inject(HttpClient);

  /* ---------- Trajets ---------- */

  listerTrajets(): Observable<Trajet[]> {
    return this.http.get<Trajet[]>('/api/trajets');
  }

  pointsRendezVous(
    trajetId: number, latitude: number, longitude: number, rayonKm: number
  ): Observable<PointRendezVous[]> {
    return this.http.get<PointRendezVous[]>(`/api/trajets/${trajetId}/points-rendez-vous`, {
      params: { latitude, longitude, rayonKm },
      timeout: 15000
    });
  }

  trajetParId(id: number): Observable<Trajet> {
    return this.http.get<Trajet>(`/api/trajets/${id}`);
  }

  /** Le Backend exige un conducteur existant : {"conducteur":{"id":...}}. */
  creerTrajet(payload: TrajetCreate): Observable<Trajet> {
    const corps = {
      conducteur: { id: payload.conducteurId },
      depart: payload.depart,
      destination: payload.destination,
      dateDepart: payload.dateDepart,
      dateArriveeEstimee: payload.dateArriveeEstimee,
      placesDisponibles: payload.placesDisponibles,
      prixParPlace: payload.prixParPlace,
      statut: payload.statut ?? 'PROGRAMME'
    };
    return this.http.post<Trajet>('/api/trajets', corps);
  }

  /* ---------- Conducteurs ---------- */

  listerConducteurs(): Observable<Conducteur[]> {
    return this.http.get<Conducteur[]>('/api/conducteurs');
  }

  creerConducteur(utilisateurId: number, numeroPermis: string): Observable<Conducteur> {
    return this.http.post<Conducteur>('/api/conducteurs', {
      utilisateurId,
      numeroPermis,
      verifie: false
    });
  }

  /* ---------- Reservations ---------- */

  listerReservations(): Observable<ReservationTrajet[]> {
    return this.http.get<ReservationTrajet[]>('/api/reservations');
  }

  /** Le Backend verifie le trajet, les doublons actifs et les places disponibles. */
  creerReservation(payload: ReservationCreate): Observable<ReservationTrajet> {
    const corps = {
      trajet: { id: payload.trajetId },
      passagerId: payload.passagerId,
      statut: payload.statut ?? 'CONFIRMEE'
    };
    return this.http.post<ReservationTrajet>('/api/reservations', corps);
  }

  /** Changement de statut (confirmation / annulation) : PUT complet attendu par le Backend. */
  changerStatutReservation(id: number, statut: StatutReservation): Observable<ReservationTrajet> {
    return this.http.put<ReservationTrajet>(`/api/reservations/${id}`, { statut });
  }

  /* ---------- Evaluations ---------- */

  listerEvaluations(): Observable<EvaluationTrajet[]> {
    return this.http.get<EvaluationTrajet[]>('/api/evaluations');
  }

  /** Le Backend exige un trajet TERMINE et un auteur avec reservation CONFIRMEE. */
  creerEvaluation(payload: EvaluationCreate): Observable<EvaluationTrajet> {
    const corps = {
      trajet: { id: payload.trajetId },
      auteurId: payload.auteurId,
      note: payload.note,
      commentaire: payload.commentaire
    };
    return this.http.post<EvaluationTrajet>('/api/evaluations', corps);
  }
}
