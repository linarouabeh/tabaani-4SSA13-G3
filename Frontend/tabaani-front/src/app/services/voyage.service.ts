import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Participation, Voyage } from '../models/voyage';

/**
 * Appelle le microservice Voyages a travers la Gateway.
 * '/api/...' est redirige vers http://localhost:8080 par proxy.conf.json.
 */
@Injectable({ providedIn: 'root' })
export class VoyageService {
  private http = inject(HttpClient);
  private baseUrl = '/api/trips';

  getAll(): Observable<Voyage[]> {
    return this.http.get<Voyage[]>(this.baseUrl);
  }

  getById(id: number): Observable<Voyage> {
    return this.http.get<Voyage>(`${this.baseUrl}/${id}`);
  }

  inscrire(voyageId: number, utilisateurId: number): Observable<Participation> {
    return this.http.post<Participation>(`${this.baseUrl}/${voyageId}/participants`, { utilisateurId });
  }
}
