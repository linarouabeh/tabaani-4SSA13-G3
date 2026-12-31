import { PointsRendezVous } from './points-rendez-vous';
import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { CovoiturageService } from '../../services/covoiturage.service';
import { PassagerProfilService } from '../../services/passager-profil.service';
import {
  EvaluationTrajet,
  Trajet,
  imageForTrajet,
  statutTrajetLabel
} from '../../models/covoiturage';

@Component({
  selector: 'app-trajet-detail',
  imports: [RouterLink, DatePipe, PointsRendezVous],
  templateUrl: './trajet-detail.html',
  styleUrl: './trajet-detail.css'
})
export class TrajetDetail implements OnInit {

  private covoiturageService = inject(CovoiturageService);
  private profilService = inject(PassagerProfilService);
  private route = inject(ActivatedRoute);

  trajet = signal<Trajet | null>(null);
  evaluations = signal<EvaluationTrajet[]>([]);
  erreur = signal<string | null>(null);
  message = signal<{ ok: boolean; texte: string } | null>(null);
  envoiReservation = signal(false);
  envoiEvaluation = signal(false);

  imageForTrajet = imageForTrajet;
  statutTrajetLabel = statutTrajetLabel;
  libellePlaces = (n: number) => `${n} ${n === 1 ? 'place disponible' : 'places disponibles'}`;
  libellePrix = (n: number) => n === 0 ? 'Gratuit' : `${n.toLocaleString('fr-FR', { maximumFractionDigits: 2 })} TND`;

  ngOnInit(): void {
    this.route.paramMap.subscribe(params => this.charger(Number(params.get('id'))));
  }

  charger(id: number): void {
    this.covoiturageService.trajetParId(id).subscribe({
      next: t => {
        this.trajet.set(t);
        this.chargerEvaluations(id);
      },
      error: err => this.erreur.set(err?.status === 404
        ? 'Ce trajet n\'existe pas.'
        : 'Impossible de charger le trajet.')
    });
  }

  /** Le Backend n'expose pas d'endpoint par trajet : liste complete filtree cote client. */
  private chargerEvaluations(trajetId: number): void {
    this.covoiturageService.listerEvaluations().subscribe({
      next: data => this.evaluations.set(data.filter(e => e.trajetId === trajetId)),
      error: () => this.evaluations.set([])
    });
  }

  /** Libelle du conducteur : nom du profil de test si connu, sinon texte neutre sans identifiant. */
  conducteurLabel(t: Trajet): string {
    return this.profilService.nomComplet(t.conducteur?.utilisateurId)
      ?? 'Conducteur du trajet';
  }

  /** Libelle de l'auteur d'un avis : nom du profil si connu, sinon texte neutre sans identifiant. */
  auteurLabel(auteurId: number): string {
    return this.profilService.nomComplet(auteurId) ?? 'Passager du trajet';
  }

  /** Messages de refus (409) differencies grace a l'etat connu du trajet. */
  private messageRefusReservation(t: Trajet, err: any): string {
    const detailBackend = err?.error?.message;
    if (detailBackend) { return detailBackend; }
    if (t.statut !== 'PROGRAMME') {
      return 'Reservation refusee : ce trajet n\'est plus ouvert aux reservations (statut '
        + this.statutTrajetLabel(t.statut) + ').';
    }
    if (t.placesDisponibles <= 0) {
      return 'Reservation refusee : trajet complet, aucune place disponible.';
    }
    return 'Reservation refusee : ce passager possede deja une reservation active sur ce trajet.';
  }

  /**
   * Reservation par nom + prenom uniquement. Le profil predefini fournit
   * l'identifiant envoye au Backend : une seule place par utilisateur et par
   * trajet, conducteur interdit sur son propre trajet, trajet ouvert avec
   * places disponibles, place deduite a la confirmation et restituee a
   * l'annulation. Tous ces controles restent appliques cote Backend sur
   * l'identifiant, jamais sur le nom.
   */
  reserver(nom: string, prenom: string): void {
    const t = this.trajet();
    if (!t) { return; }

    const profil = this.profilService.trouver(nom, prenom);
    if (!profil) {
      this.message.set({
        ok: false,
        texte: 'Nom inconnu : verifie ton prenom et ton nom.'
      });
      return;
    }
    const id = profil.utilisateurId;

    // Regle cote client : le conducteur ne reserve pas son propre trajet
    // (comparaison avec l'utilisateurId du conducteur embarque dans le JSON).
    const utilisateurConducteur = t.conducteur?.utilisateurId ?? null;
    if (utilisateurConducteur !== null && id === utilisateurConducteur) {
      this.message.set({
        ok: false,
        texte: 'Reservation refusee : tu es le conducteur de ce trajet, un conducteur ne peut pas reserver sa propre place.'
      });
      return;
    }

    this.envoiReservation.set(true);
    this.covoiturageService.creerReservation({ trajetId: t.id, passagerId: id, statut: 'CONFIRMEE' })
      .subscribe({
        next: () => {
          this.envoiReservation.set(false);
          this.message.set({ ok: true, texte: 'Place reservee et confirmee pour ' + profil.prenom + ' ' + profil.nom + ' !' });
          this.charger(t.id);   // actualise les places disponibles affichees
        },
        error: err => {
          this.envoiReservation.set(false);
          const texte = err?.status === 409
            ? this.messageRefusReservation(t, err)
            : (err?.error?.message
              ?? 'Donnees invalides : verifie le nom et le prenom saisis.');
          this.message.set({ ok: false, texte });
        }
      });
  }

  /**
   * Evaluation par nom + prenom : le profil predefini fournit l'auteurId
   * envoye au Backend, qui verifie seul l'autorisation (trajet TERMINE et
   * reservation CONFIRMEE de l'auteur), la note 1-5 et les champs obligatoires.
   */
  evaluer(nom: string, prenom: string, note: string, commentaire: string): void {
    const t = this.trajet();
    if (!t) { return; }

    const profil = this.profilService.trouver(nom, prenom);
    if (!profil) {
      this.message.set({
        ok: false,
        texte: 'Nom inconnu : verifie ton prenom et ton nom.'
      });
      return;
    }
    const auteur = profil.utilisateurId;

    const n = Number(note);
    if (!Number.isInteger(n) || n < 1 || n > 5) {
      this.message.set({ ok: false, texte: 'La note doit etre comprise entre 1 et 5.' });
      return;
    }
    this.envoiEvaluation.set(true);
    this.covoiturageService.creerEvaluation({
      trajetId: t.id,
      auteurId: auteur,
      note: n,
      commentaire: commentaire.trim() || undefined
    }).subscribe({
      next: () => {
        this.envoiEvaluation.set(false);
        this.message.set({ ok: true, texte: 'Merci pour ton evaluation, ' + profil.prenom + ' !' });
        this.chargerEvaluations(t.id);
      },
      error: err => {
        this.envoiEvaluation.set(false);
        const texte = err?.error?.message
          ?? 'Evaluation refusee : seuls les passagers ayant une reservation CONFIRMEE sur ce trajet TERMINE peuvent l\'evaluer.';
        this.message.set({ ok: false, texte });
      }
    });
  }
}
