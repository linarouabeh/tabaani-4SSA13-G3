import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { VoyageService } from '../../services/voyage.service';
import { CurrentUserService } from '../../services/current-user.service';
import {
  BudgetResponse, ItineraireResponse, KitResponse, LieuDisponible, Participation, SagaStatut, Voyage,
  imageFor, placesRestantes, statutParticipationLabel, typeLabel
} from '../../models/voyage';
import { VoyageMap, PointCarte } from '../../components/voyage-map/voyage-map';
import { VoyageMeteo } from '../../components/voyage-meteo/voyage-meteo';
import { VoyageDecouverte } from '../../components/voyage-decouverte/voyage-decouverte';

type Onglet = 'participants' | 'itineraire' | 'budget' | 'kit' | 'annulation';

@Component({
  selector: 'app-voyage-detail',
  imports: [RouterLink, DatePipe, DecimalPipe, VoyageMap, VoyageMeteo, VoyageDecouverte],
  templateUrl: './voyage-detail.html',
  styleUrl: './voyage-detail.css'
})
export class VoyageDetail implements OnInit {

  private voyageService = inject(VoyageService);
  private route = inject(ActivatedRoute);
  user = inject(CurrentUserService);

  voyage = signal<Voyage | null>(null);
  erreur = signal<string | null>(null);
  message = signal<{ ok: boolean; texte: string } | null>(null);

  // Espace organisateur
  onglet = signal<Onglet>('participants');
  participants = signal<Participation[]>([]);
  itineraire = signal<ItineraireResponse | null>(null);
  budget = signal<BudgetResponse | null>(null);
  kit = signal<KitResponse | null>(null);
  saga = signal<SagaStatut | null>(null);
  nbParticipants = signal<number | null>(null);
  confirmationAnnulation = signal(false);
  chargementOutil = signal(false);
  erreurOutil = signal<string | null>(null);

  imageFor = imageFor;
  typeLabel = typeLabel;
  placesRestantes = placesRestantes;
  statutParticipationLabel = statutParticipationLabel;

  /** Suis-je l'organisateur de ce voyage ? */
  estOrganisateur = computed(() => {
    const v = this.voyage();
    return !!v && this.user.estConnecte() && v.organisateurId === this.user.id();
  });

  /** Ma participation a ce voyage (hors annulee). */
  maParticipation = computed<Participation | null>(() => {
    const v = this.voyage();
    if (!v || !this.user.estConnecte()) return null;
    return (v.participations ?? []).find(p => p.utilisateurId === this.user.id() && p.statut !== 'ANNULE') ?? null;
  });

  enAttenteCount = computed(() =>
    (this.voyage()?.participations ?? []).filter(p => p.statut === 'EN_ATTENTE').length);

  // ===== Carte de l'itineraire =====
  lieux = signal<LieuDisponible[]>([]);

  /** Etapes du voyage placees sur la carte grace aux coordonnees des lieux (microservice Lieux). */
  pointsCarte = computed<PointCarte[]>(() => {
    const parId = new Map(this.lieux().map(l => [l.id, l]));
    return (this.voyage()?.etapes ?? [])
      .filter(e => e.lieuId != null)
      .map(e => ({ etape: e, lieu: parId.get(e.lieuId!) }))
      .filter(x => x.lieu?.latitude != null && x.lieu?.longitude != null)
      .map(x => ({
        nom: x.etape.nom,
        lat: x.lieu!.latitude!,
        lon: x.lieu!.longitude!,
        ordre: x.etape.ordre,
        date: (x.etape.dateArrivee ?? this.voyage()!.dateDepart).substring(0, 10)
      }));
  });

  /** Distance et duree reelles par la route (OSRM), recues de la carte. */
  routeInfo = signal<{ km: number; minutes: number } | null>(null);

  dureeTexte(minutes: number): string {
    const h = Math.floor(minutes / 60);
    const m = minutes % 60;
    return h > 0 ? `${h} h ${m.toString().padStart(2, '0')}` : `${m} min`;
  }

  ngOnInit(): void {
    this.route.paramMap.subscribe(params => this.charger(Number(params.get('id'))));
    this.voyageService.getLieuxDisponibles().subscribe({
      next: l => this.lieux.set(l),
      error: () => this.lieux.set([])
    });
  }

  charger(id: number): void {
    this.voyageService.getById(id).subscribe({
      next: v => {
        this.voyage.set(v);
        if (this.estOrganisateur()) this.chargerParticipants();
      },
      error: err => this.erreur.set(err.status === 404 ? 'Ce voyage n\'existe pas.' : 'Impossible de charger le voyage.')
    });
  }

  recharger(): void {
    const v = this.voyage();
    if (v) this.charger(v.id);
  }

  private erreurHttp(err: any, defaut: string): string {
    return err?.error?.message ?? defaut;
  }

  // ===================== Participant =====================

  inscrire(): void {
    const v = this.voyage();
    const uid = this.user.id();
    if (!v || !uid) return;
    this.voyageService.inscrire(v.id, uid).subscribe({
      next: p => {
        this.message.set(p.statut === 'EN_ATTENTE'
          ? { ok: true, texte: 'Le voyage est complet : tu es en liste d\'attente. Tu seras prevenu si une place se libere.' }
          : { ok: true, texte: 'Inscription reussie ! Pense a payer pour confirmer ta place.' });
        this.recharger();
      },
      error: err => this.message.set({ ok: false, texte: this.erreurHttp(err, 'Erreur lors de l\'inscription.') })
    });
  }

  /** Simule le paiement -> CONFIRME (et recalcul du prix F6 cote backend). */
  confirmer(): void {
    const v = this.voyage();
    const p = this.maParticipation();
    if (!v || !p) return;
    const ancienPrix = v.prix;
    this.voyageService.confirmer(v.id, p.id).subscribe({
      next: () => {
        this.voyageService.getById(v.id).subscribe(nv => {
          this.voyage.set(nv);
          this.message.set(nv.prix < ancienPrix
            ? { ok: true, texte: `Paiement confirme ! Plus on est nombreux, moins on paie : le prix passe de ${ancienPrix} a ${nv.prix} TND.` }
            : { ok: true, texte: 'Paiement confirme, ta place est reservee.' });
          if (this.estOrganisateur()) this.chargerParticipants();
        });
      },
      error: err => this.message.set({ ok: false, texte: this.erreurHttp(err, 'Confirmation impossible.') })
    });
  }

  annulerMaParticipation(): void {
    const v = this.voyage();
    const p = this.maParticipation();
    if (!v || !p) return;
    this.voyageService.annulerParticipation(v.id, p.id).subscribe({
      next: () => {
        this.message.set({ ok: true, texte: 'Inscription annulee. Si quelqu\'un attendait, il recoit ta place automatiquement.' });
        this.recharger();
      },
      error: err => this.message.set({ ok: false, texte: this.erreurHttp(err, 'Annulation impossible.') })
    });
  }

  // ===================== Organisateur =====================

  changerOnglet(o: Onglet): void {
    this.onglet.set(o);
    this.erreurOutil.set(null);
    if (o === 'participants') this.chargerParticipants();
    if (o === 'budget' && !this.budget()) this.simulerBudget();
    if (o === 'kit' && !this.kit()) this.chargerKit();
    if (o === 'annulation') this.chargerSaga();
  }

  chargerParticipants(): void {
    const v = this.voyage();
    if (!v) return;
    this.voyageService.getParticipants(v.id).subscribe({
      next: ps => this.participants.set(ps),
      error: () => this.participants.set([])
    });
  }

  optimiser(appliquer: boolean): void {
    const v = this.voyage();
    if (!v) return;
    this.chargementOutil.set(true);
    this.erreurOutil.set(null);
    this.voyageService.optimiserItineraire(v.id, appliquer).subscribe({
      next: r => {
        this.itineraire.set(r);
        this.chargementOutil.set(false);
        if (appliquer) this.recharger();
      },
      error: err => {
        this.erreurOutil.set(this.erreurHttp(err, 'Optimisation impossible.'));
        this.chargementOutil.set(false);
      }
    });
  }

  simulerBudget(): void {
    const v = this.voyage();
    if (!v) return;
    this.chargementOutil.set(true);
    this.erreurOutil.set(null);
    this.voyageService.simulerBudget(v.id, this.nbParticipants() ?? undefined).subscribe({
      next: r => {
        this.budget.set(r);
        this.chargementOutil.set(false);
      },
      error: err => {
        this.erreurOutil.set(this.erreurHttp(err, 'Simulation impossible.'));
        this.chargementOutil.set(false);
      }
    });
  }

  chargerKit(): void {
    const v = this.voyage();
    if (!v) return;
    this.chargementOutil.set(true);
    this.erreurOutil.set(null);
    this.voyageService.getKit(v.id, this.nbParticipants() ?? undefined).subscribe({
      next: r => {
        this.kit.set(r);
        this.chargementOutil.set(false);
      },
      error: err => {
        this.erreurOutil.set(this.erreurHttp(err, 'Kit indisponible.'));
        this.chargementOutil.set(false);
      }
    });
  }

  changerNbParticipants(valeur: string): void {
    const n = Number(valeur);
    this.nbParticipants.set(n > 0 ? n : null);
  }

  chargerSaga(): void {
    const v = this.voyage();
    if (!v) return;
    this.voyageService.getStatutSaga(v.id).subscribe({
      next: s => this.saga.set(s),
      error: () => this.saga.set(null)
    });
  }

  annulerVoyage(): void {
    const v = this.voyage();
    if (!v) return;
    if (!this.confirmationAnnulation()) {
      this.confirmationAnnulation.set(true);      // 1er clic : demande de confirmation
      return;
    }
    this.confirmationAnnulation.set(false);
    this.voyageService.annulerAvecSaga(v.id).subscribe({
      next: s => {
        this.saga.set(s);
        this.recharger();
      },
      error: err => this.erreurOutil.set(this.erreurHttp(err, 'Annulation impossible.'))
    });
  }
}
