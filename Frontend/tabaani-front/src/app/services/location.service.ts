import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { NouveauVehicule, Notification, Reservation, Vehicule } from '../models/location';

/** Microservice Location, via la Gateway (voir proxy.conf.json et nginx.conf). */
@Injectable({ providedIn: 'root' })
export class LocationService {
  private http = inject(HttpClient);

  vehicules(city: string): Observable<Vehicule[]> {
    const params = city ? new HttpParams().set('city', city) : new HttpParams();
    return this.http.get<Vehicule[]>('/api/vehicules', { params });
  }

  ajouter(v: NouveauVehicule): Observable<Vehicule> {
    return this.http.post<Vehicule>('/api/vehicules', v);
  }

  reserver(vehicleId: number, pickupDateTime: string, returnDateTime: string): Observable<Reservation> {
    return this.http.post<Reservation>('/api/locations', { vehicleId, pickupDateTime, returnDateTime });
  }

  reservations(): Observable<Reservation[]> {
    return this.http.get<Reservation[]>('/api/locations');
  }

  changer(id: number, action: 'annulation' | 'confirmation'): Observable<Reservation> {
    return this.http.patch<Reservation>(`/api/locations/${id}/${action}`, {});
  }

  resume(id: number): Observable<{ caution: { status: string } | null }> {
    return this.http.get<{ caution: { status: string } | null }>(`/api/orchestrateur/reservations/${id}/resume`);
  }

  notifications(): Observable<{ items: Notification[] }> {
    return this.http.get<{ items: Notification[] }>('/api/notifications');
  }

  marquerLue(id: number): Observable<unknown> {
    return this.http.patch(`/api/notifications/${id}/read`, {});
  }

  inspecter(id: number, inspectionType: 'CHECK_IN' | 'CHECK_OUT', degats: boolean): Observable<unknown> {
    return this.http.post(`/api/locations/${id}/inspections`, {
      inspectionType,
      inspectionResult: degats ? 'DOMMAGES_CONSTATES' : 'CONFORME',
    });
  }
}
