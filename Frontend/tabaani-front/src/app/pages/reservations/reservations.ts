import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { CovoiturageService } from '../../services/covoiturage.service';
import { PassagerProfilService } from '../../services/passager-profil.service';
import {
  ReservationTrajet,
  StatutReservation,
  messageErreurHttp,
  statutReservationLabel
} from '../../models/covoiturage';

@Component({
  selector: 'app-reservations',
  imports: [RouterLink, DatePipe],
  templateUrl: './reservations.html',
  styleUrl: './reservations.css'
})
export class MesReservations implements OnInit {

  private covoiturageService = inject(CovoiturageService);
  private profilService = inject(PassagerProfilService);

  reservations = signal<ReservationTrajet[]>([]);
  chargement = signal(true);
  erreur = signal<string | null>(null);
  message = signal<{ ok: boolean; texte: string } | null>(null);

  nomFiltre = signal('');                              // filtre par nom + prenom du profil local
  prenomFiltre = signal('');
  statutFiltre = signal<'' | StatutReservation>('');  // '' = tous les statuts

  statutReservationLabel = statutReservationLabel;

  /** Libelle passager affiche sur les cartes : nom du profil si connu, sinon libelle neutre sans identifiant. */
  nomPassager(r: ReservationTrajet): string {
    return this.profilService.nomComplet(r.passagerId) ?? 'Passager';
  }

  /**
   * Filtre par nom + prenom : le couple saisi est resolu vers l'identifiant
   * utilisateur du profil local. Aucun identifiant n'est deduit du nom : sans
   * profil correspondant, aucune carte n'est affichee et un message precise
   * le probleme. Le tri reste antichronologique (plus recentes en premier).
   */
  filtrees = computed(() => {
    const n = this.nomFiltre().trim().toLowerCase();
    const p = this.prenomFiltre().trim().toLowerCase();
    const s = this.statutFiltre();

    let liste = this.reservations();
    if (n && p) {
      const profil = this.profilService.trouver(this.nomFiltre(), this.prenomFiltre());
      liste = profil
        ? liste.filter(r => r.passagerId === profil.utilisateurId)
        : [];
    }
    if (s) {
      liste = liste.filter(r => r.statut === s);
    }
    return [...liste].sort((a, b) => b.dateReservation.localeCompare(a.dateReservation));
  });

  /** Message affiche quand le couple nom/prenom ne correspond a aucun profil local. */
  profilInconnu = computed(() => {
    const n = this.nomFiltre().trim().toLowerCase();
    const p = this.prenomFiltre().trim().toLowerCase();
    if (!n || !p) { return null; }
    return this.profilService.trouver(this.nomFiltre(), this.prenomFiltre())
      ? null
      : 'Nom inconnu : verifie le prenom et le nom saisis.';
  });

  ngOnInit(): void {
    this.covoiturageService.listerReservations().subscribe({
      next: data => { this.reservations.set(data); this.chargement.set(false); },
      error: err => {
        this.chargement.set(false);
        this.erreur.set(err?.status === 0
          ? 'Service momentanement indisponible. Reessaie dans un instant.'
          : 'Impossible de charger les reservations.');
      }
    });
  }

  onNom(event: Event): void {
    this.nomFiltre.set((event.target as HTMLInputElement).value);
  }

  onPrenom(event: Event): void {
    this.prenomFiltre.set((event.target as HTMLInputElement).value);
  }

  onStatut(event: Event): void {
    this.statutFiltre.set(((event.target as HTMLSelectElement).value || '') as '' | StatutReservation);
  }

  /** Confirmation d'une reservation EN_ATTENTE : occupe une place cote Backend. */
  confirmer(r: ReservationTrajet): void {
    this.covoiturageService.changerStatutReservation(r.id, 'CONFIRMEE').subscribe({
      next: maj => this.appliquer(maj, 'Reservation confirmee.'),
      error: err => this.message.set({
        ok: false,
        texte: messageErreurHttp(err, 'Confirmation refusee : trajet complet ou non ouvert aux reservations.')
      })
    });
  }

  /** Annulation d'une reservation active : libere la place cote Backend. */
  annuler(r: ReservationTrajet): void {
    const confirme = window.confirm(
      'Annuler la reservation n°' + r.id + ' de ' + this.nomPassager(r) + ' ? La place sera restituee au trajet.');
    if (!confirme) { return; }
    this.covoiturageService.changerStatutReservation(r.id, 'ANNULEE').subscribe({
      next: maj => this.appliquer(maj, 'Reservation annulee : la place est restituee au trajet.'),
      error: err => this.message.set({
        ok: false,
        texte: messageErreurHttp(err, 'Annulation impossible.')
      })
    });
  }

  private appliquer(maj: ReservationTrajet, texte: string): void {
    this.reservations.update(liste => liste.map(r => r.id === maj.id ? maj : r));
    this.message.set({ ok: true, texte });
  }
}
