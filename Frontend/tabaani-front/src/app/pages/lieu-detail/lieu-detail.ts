import { AuthService } from '../../auth/auth.service';
import { Component, OnInit, OnDestroy, computed, inject, signal } from '@angular/core';

import { DomSanitizer } from '@angular/platform-browser';

import { ActivatedRoute, Router, RouterLink } from '@angular/router';

import { HttpErrorResponse } from '@angular/common/http';

import { Subscription, finalize } from 'rxjs';

import { LieuService } from '../../services/lieu.service';

import { Avis, Lieu, Photo, imageForLieu } from '../../models/lieu';

import { messageErreurHttp } from '../../models/covoiturage';

// Composants existants
import { LieuPhotos } from '../lieu-photos/lieu-photos';
import { LieuAvis } from '../lieu-avis/lieu-avis';
import { LieuSimilaires } from '../lieu-similaires/lieu-similaires';

// F1 - Compatibilité d'itinéraire
import { CompatibiliteItineraire } from '../compatibilite-itineraire/compatibilite-itineraire';

// F2 - Recommandation de matériel
import { RecommandationMateriel } from '../recommandation-materiel/recommandation-materiel';

// F4 - Gestion des fermetures temporaires
import { FermetureLieu } from '../fermeture-lieu/fermeture-lieu';

// F4 - Remplacement intelligent d'un lieu
import { RemplacementLieu } from '../remplacement-lieu/remplacement-lieu';

@Component({
  selector: 'app-lieu-detail',
  standalone: true,

  imports: [
    RouterLink,

    // Gestion des lieux
    LieuPhotos,
    LieuAvis,
    LieuSimilaires,

    // F1 - Compatibilité d'itinéraire
    CompatibiliteItineraire,

    // F2 - Recommandation de matériel
    RecommandationMateriel,

    // F4 - Gestion des fermetures
    FermetureLieu,

    // F4 - Remplacement intelligent
    RemplacementLieu,
  ],

  templateUrl: './lieu-detail.html',
  styleUrl: './lieu-detail.css',
})
export class LieuDetail implements OnInit, OnDestroy {
  // ==========================================
  // Injection des dépendances
  // ==========================================

  private readonly lieuService = inject(LieuService);
  readonly authService = inject(AuthService);

  private readonly route = inject(ActivatedRoute);

  private readonly router = inject(Router);

  private readonly sanitizer = inject(DomSanitizer);

  // ==========================================
  // Gestion des abonnements RxJS
  // ==========================================

  private readonly abonnements = new Subscription();

  private chargementLieu?: Subscription;

  // ==========================================
  // Signals Angular
  // ==========================================

  lieu = signal<Lieu | null>(null);

  photos = signal<Photo[]>([]);

  avis = signal<Avis[]>([]);

  erreur = signal<string | null>(null);

  message = signal<{
    ok: boolean;
    texte: string;
  } | null>(null);

  suppression = signal(false);

  // ==========================================
  // Gestion des images
  // ==========================================

  imageForLieu = imageForLieu;

  // ==========================================
  // Validation des coordonnées géographiques
  // ==========================================

  private readonly coordonnees = computed(() => {
    const l = this.lieu();

    if (!l || l.latitude == null || l.longitude == null) {
      return null;
    }

    const lat = Number(l.latitude);
    const lon = Number(l.longitude);

    if (
      !Number.isFinite(lat) ||
      !Number.isFinite(lon) ||
      lat < -90 ||
      lat > 90 ||
      lon < -180 ||
      lon > 180
    ) {
      return null;
    }

    return { lat, lon };
  });

  // ==========================================
  // Carte géographique OpenStreetMap
  // ==========================================

  carteUrl = computed(() => {
    const position = this.coordonnees();

    if (!position) {
      return null;
    }

    const { lat, lon } = position;

    const cadre = [lon - 0.01, lat - 0.005, lon + 0.01, lat + 0.005].join(',');

    const url = `https://www.openstreetmap.org/export/embed.html?bbox=${cadre}&layer=mapnik&marker=${lat},${lon}`;

    return this.sanitizer.bypassSecurityTrustResourceUrl(url);
  });

  // ==========================================
  // Lien vers OpenStreetMap
  // ==========================================

  carteLien = computed(() => {
    const position = this.coordonnees();

    if (!position) {
      return '';
    }

    const { lat, lon } = position;

    return `https://www.openstreetmap.org/?mlat=${lat}&mlon=${lon}#map=16/${lat}/${lon}`;
  });

  // ==========================================
  // Initialisation du composant
  // ==========================================

  ngOnInit(): void {
    const abonnement = this.route.paramMap.subscribe((params) => {
      const id = Number(params.get('id'));

      this.charger(id);
    });

    this.abonnements.add(abonnement);
  }

  // ==========================================
  // Destruction du composant
  // ==========================================

  ngOnDestroy(): void {
    this.chargementLieu?.unsubscribe();

    this.abonnements.unsubscribe();
  }

  // ==========================================
  // Chargement des informations du lieu
  // ==========================================

  charger(id: number): void {
    // Annuler le chargement précédent

    this.chargementLieu?.unsubscribe();

    // Réinitialisation lors du changement de lieu

    this.lieu.set(null);
    this.photos.set([]);
    this.avis.set([]);
    this.erreur.set(null);
    this.message.set(null);

    // Vérification de l'identifiant

    if (!Number.isInteger(id) || id <= 0) {
      this.erreur.set('Identifiant du lieu invalide.');

      return;
    }

    // Communication avec le backend
    // via le proxy Angular et l'API Gateway

    this.chargementLieu = this.lieuService.lieuParId(id).subscribe({
      next: (l) => {
        this.lieu.set(l);
      },

      error: (err: HttpErrorResponse) => {
        switch (err.status) {
          case 400:
            this.erreur.set('La demande de consultation est invalide.');

            break;

          case 404:
            this.erreur.set("Ce lieu n'existe pas.");

            break;

          case 503:
            this.erreur.set('Le service Lieux est temporairement indisponible.');

            break;

          case 0:
            this.erreur.set('Impossible de joindre le serveur.');

            break;

          default:
            this.erreur.set('Impossible de charger les informations du lieu.');
        }
      },
    });
  }

  // ==========================================
  // F5 - Suppression d'un lieu
  // Communication asynchrone RabbitMQ
  // Publication gérée par le backend
  // ==========================================

  supprimer(l: Lieu): void {
    if (!this.authService.isAdmin()) {
      this.message.set({ ok: false, texte: 'Acces refuse : cette action est reservee aux administrateurs.' });
      return;
    }

    // Protection contre les doubles clics

    if (this.suppression()) {
      return;
    }

    // Vérification des photos et des avis

    if (this.photos().length || this.avis().length) {
      this.message.set({
        ok: false,
        texte: "Supprime d'abord les photos et les avis de ce lieu.",
      });

      return;
    }

    // Confirmation avant suppression

    const confirme = window.confirm(`Supprimer le lieu "${l.nom}" ? Cette action est définitive.`);

    if (!confirme) {
      return;
    }

    this.suppression.set(true);

    this.message.set(null);

    // Appel du backend

    const abonnement = this.lieuService
      .supprimerLieu(l.id)
      .pipe(finalize(() => this.suppression.set(false)))
      .subscribe({
        next: () => {
          if (this.lieu()?.id === l.id) {
            this.router.navigate(['/lieux']);
          }
        },

        error: (err: HttpErrorResponse) => {
          if (this.lieu()?.id !== l.id) {
            return;
          }

          if (err.status === 409) {
            this.message.set({
              ok: false,
              texte:
                'Impossible de supprimer ce lieu. Vérifiez les photos, les avis et les fermetures associés.',
            });

            return;
          }

          this.message.set({
            ok: false,
            texte: messageErreurHttp(err, 'Suppression impossible.'),
          });
        },
      });

    this.abonnements.add(abonnement);
  }
}
