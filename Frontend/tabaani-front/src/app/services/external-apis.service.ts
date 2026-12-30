import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, catchError, map, of, switchMap } from 'rxjs';

export interface MeteoJour {
  date: string;
  code: number;
  tMax: number;
  tMin: number;
  pluie: number | null;      // probabilite de pluie (%)
}

export interface RouteRoutiere {
  coords: [number, number][]; // [lat, lon]
  km: number;
  minutes: number;
}

export interface InfoLieu {
  titre: string;
  extrait: string;
  image?: string;
  url: string;
}

/**
 * APIs externes gratuites, appelees directement par le navigateur :
 *  - Open-Meteo  : meteo
 *  - OSRM        : itineraire routier reel
 *  - Wikipedia   : description des lieux
 * En cas d'erreur, on renvoie null (la page reste utilisable).
 */
@Injectable({ providedIn: 'root' })
export class ExternalApisService {
  private http = inject(HttpClient);

  /** Prevision du jour (disponible jusqu'a 16 jours a l'avance). */
  meteo(lat: number, lon: number, date: string): Observable<MeteoJour | null> {
    const url = 'https://api.open-meteo.com/v1/forecast'
      + `?latitude=${lat}&longitude=${lon}`
      + '&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max'
      + `&timezone=auto&start_date=${date}&end_date=${date}`;
    return this.http.get<any>(url).pipe(
      map(r => r?.daily?.time?.length ? {
        date: r.daily.time[0],
        code: r.daily.weather_code[0],
        tMax: Math.round(r.daily.temperature_2m_max[0]),
        tMin: Math.round(r.daily.temperature_2m_min[0]),
        pluie: r.daily.precipitation_probability_max?.[0] ?? null
      } : null),
      catchError(() => of(null))
    );
  }

  /** Itineraire routier reel entre les points (dans l'ordre). */
  route(points: [number, number][]): Observable<RouteRoutiere | null> {
    if (points.length < 2) return of(null);
    const coords = points.map(([lat, lon]) => `${lon},${lat}`).join(';');
    const url = `https://router.project-osrm.org/route/v1/driving/${coords}?overview=full&geometries=geojson`;
    return this.http.get<any>(url).pipe(
      map(r => {
        const route = r?.routes?.[0];
        if (!route) return null;
        return {
          coords: route.geometry.coordinates.map(([lon, lat]: [number, number]) => [lat, lon] as [number, number]),
          km: Math.round(route.distance / 100) / 10,
          minutes: Math.round(route.duration / 60)
        };
      }),
      catchError(() => of(null))
    );
  }

  /** Resume Wikipedia (francais) du lieu. */
  wikipedia(nom: string): Observable<InfoLieu | null> {
    const recherche = 'https://fr.wikipedia.org/w/api.php?action=query&list=search&srlimit=1&format=json&origin=*'
      + `&srsearch=${encodeURIComponent(nom)}`;
    return this.http.get<any>(recherche).pipe(
      switchMap(r => {
        const titre: string | undefined = r?.query?.search?.[0]?.title;
        if (!titre) return of(null);
        const page = encodeURIComponent(titre.replace(/ /g, '_'));
        return this.http.get<any>(`https://fr.wikipedia.org/api/rest_v1/page/summary/${page}`).pipe(
          map(s => ({
            titre: s.title,
            extrait: s.extract,
            image: s.thumbnail?.source,
            url: s.content_urls?.desktop?.page ?? `https://fr.wikipedia.org/wiki/${page}`
          }))
        );
      }),
      catchError(() => of(null))
    );
  }
}

/** Codes meteo WMO -> icone + libelle. */
export function meteoInfo(code: number): { icone: string; libelle: string } {
  if (code === 0) return { icone: '\u2600\uFE0F', libelle: 'Ensoleille' };
  if (code <= 2) return { icone: '\uD83C\uDF24\uFE0F', libelle: 'Peu nuageux' };
  if (code === 3) return { icone: '\u2601\uFE0F', libelle: 'Couvert' };
  if (code <= 48) return { icone: '\uD83C\uDF2B\uFE0F', libelle: 'Brouillard' };
  if (code <= 57) return { icone: '\uD83C\uDF26\uFE0F', libelle: 'Bruine' };
  if (code <= 67) return { icone: '\uD83C\uDF27\uFE0F', libelle: 'Pluie' };
  if (code <= 77) return { icone: '\u2744\uFE0F', libelle: 'Neige' };
  if (code <= 82) return { icone: '\uD83C\uDF26\uFE0F', libelle: 'Averses' };
  return { icone: '\u26C8\uFE0F', libelle: 'Orage' };
}
