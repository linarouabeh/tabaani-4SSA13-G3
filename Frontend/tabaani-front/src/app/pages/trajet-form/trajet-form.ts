import { Component, OnInit, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { CovoiturageService } from '../../services/covoiturage.service';
import { PassagerProfilService } from '../../services/passager-profil.service';
import { Conducteur, messageErreurHttp } from '../../models/covoiturage';

@Component({
  selector: 'app-trajet-form',
  imports: [RouterLink],
  templateUrl: './trajet-form.html'
})
export class TrajetForm implements OnInit {

  private covoiturageService = inject(CovoiturageService);
  private profilService = inject(PassagerProfilService);
  private router = inject(Router);

  conducteurs = signal<Conducteur[]>([]);
  chargement = signal(true);
  envoi = signal(false);
  message = signal<{ ok: boolean; texte: string } | null>(null);

  ngOnInit(): void {
    this.covoiturageService.listerConducteurs().subscribe({
      next: data => {
        this.conducteurs.set(data);
        this.chargement.set(false);
      },
      error: () => {
        this.conducteurs.set([]);
        this.chargement.set(false);
      }
    });
  }

  labelConducteur(c: Conducteur): string {
    return this.profilService.nomComplet(c.utilisateurId)
      ?? 'Conducteur (permis ' + c.numeroPermis + ')';
  }

  creerConducteur(utilisateurId: string, numeroPermis: string): void {
    const uid = Number(utilisateurId);
    const permis = numeroPermis.trim();

    if (!uid || uid < 1 || !permis) {
      this.message.set({
        ok: false,
        texte: 'Identifiant utilisateur et numéro de permis obligatoires.'
      });
      return;
    }

    this.covoiturageService.creerConducteur(uid, permis).subscribe({
      next: c => {
        this.conducteurs.update(liste => [...liste, c]);
        this.message.set({
          ok: true,
          texte: 'Conducteur créé. Tu peux proposer ton trajet.'
        });
      },
      error: err => this.message.set({
        ok: false,
        texte: messageErreurHttp(
          err,
          'Conducteur refusé : cet utilisateur est peut-être déjà conducteur.'
        )
      })
    });
  }

  creerTrajet(
    conducteurId: string,
    depart: string,
    destination: string,
    dateDepart: string,
    dateArriveeEstimee: string,
    places: string,
    prix: string
  ): void {

    const cid = Number(conducteurId);
    const d = depart.trim();
    const dest = destination.trim();
    const nbPlaces = Number(places);
    const prixPlace = Number(prix);

    this.message.set(null);

    // Validation conducteur
    if (!cid || cid < 1) {
      this.message.set({
        ok: false,
        texte: 'Sélectionne un conducteur.'
      });
      return;
    }

    // Validation départ et destination
    if (!d || !dest) {
      this.message.set({
        ok: false,
        texte: 'Départ et destination obligatoires.'
      });
      return;
    }

    // Validation date de départ
    if (!dateDepart) {
      this.message.set({
        ok: false,
        texte: 'Date de départ obligatoire.'
      });
      return;
    }

    const departDate = new Date(dateDepart);

    if (
      !Number.isFinite(departDate.getTime()) ||
      departDate <= new Date()
    ) {
      this.message.set({
        ok: false,
        texte: 'La date de départ doit être valide et dans le futur.'
      });
      return;
    }

    // Validation date d'arrivée estimée
    if (!dateArriveeEstimee) {
      this.message.set({
        ok: false,
        texte: "Date d'arrivée estimée obligatoire."
      });
      return;
    }

    const arriveeDate = new Date(dateArriveeEstimee);

    if (
      !Number.isFinite(arriveeDate.getTime()) ||
      arriveeDate <= departDate
    ) {
      this.message.set({
        ok: false,
        texte: "La date d'arrivée doit être après la date de départ."
      });
      return;
    }

    // Validation places
    if (!Number.isInteger(nbPlaces) || nbPlaces < 1) {
      this.message.set({
        ok: false,
        texte: 'Nombre de places invalide (au moins 1).'
      });
      return;
    }

    // Validation prix
    if (!prix.trim() || !Number.isFinite(prixPlace) || prixPlace < 0) {
      this.message.set({
        ok: false,
        texte: 'Prix par place invalide (positif ou nul).'
      });
      return;
    }

    // Envoi au backend
    this.envoi.set(true);

    this.covoiturageService.creerTrajet({
      conducteurId: cid,
      depart: d,
      destination: dest,
      dateDepart: dateDepart,
      dateArriveeEstimee: dateArriveeEstimee,
      placesDisponibles: nbPlaces,
      prixParPlace: prixPlace
    }).subscribe({
      next: t => {
        this.envoi.set(false);
        this.message.set({
          ok: true,
          texte: 'Trajet créé ! Redirection vers ses détails.'
        });

        setTimeout(() => {
          this.router.navigate(['/covoiturage/trajets', t.id]);
        }, 900);
      },

      error: err => {
        this.envoi.set(false);
        this.message.set({
          ok: false,
          texte: messageErreurHttp(
            err,
            'Trajet refusé : vérifie les informations saisies.'
          )
        });
      }
    });
  }
}
