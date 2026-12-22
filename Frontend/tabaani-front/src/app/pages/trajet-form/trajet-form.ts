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
      next: data => { this.conducteurs.set(data); this.chargement.set(false); },
      error: () => { this.conducteurs.set([]); this.chargement.set(false); }
    });
  }

  /** Libelle d'un conducteur : nom du profil si connu, sinon libelle metier sans identifiant technique. */
  labelConducteur(c: Conducteur): string {
    return this.profilService.nomComplet(c.utilisateurId)
      ?? 'Conducteur (permis ' + c.numeroPermis + ')';
  }

  /** Le Backend exige un conducteur existant : creation prealable possible ici. */
  creerConducteur(utilisateurId: string, numeroPermis: string): void {
    const uid = Number(utilisateurId);
    const permis = numeroPermis.trim();
    if (!uid || uid < 1 || !permis) {
      this.message.set({ ok: false, texte: 'Identifiant utilisateur et numero de permis obligatoires.' });
      return;
    }
    this.covoiturageService.creerConducteur(uid, permis).subscribe({
      next: c => {
        this.conducteurs.update(liste => [...liste, c]);
        this.message.set({ ok: true, texte: 'Conducteur cree (id ' + c.id + '). Tu peux proposer ton trajet.' });
      },
      error: err => this.message.set({
        ok: false,
        texte: messageErreurHttp(err, 'Conducteur refuse : cet utilisateurId est peut-etre deja conducteur.')
      })
    });
  }

  creerTrajet(conducteurId: string, depart: string, destination: string,
              dateDepart: string, places: string, prix: string): void {
    const cid = Number(conducteurId);
    const d = depart.trim();
    const dest = destination.trim();
    const nbPlaces = Number(places);
    const prixPlace = Number(prix);

    // Validations cote client (le Backend revalide tout)
    if (!cid || cid < 1) {
      this.message.set({ ok: false, texte: 'Selectionne un conducteur (ou cree-en un ci-dessus).' });
      return;
    }
    if (!d || !dest) {
      this.message.set({ ok: false, texte: 'Depart et destination obligatoires.' });
      return;
    }
    if (!dateDepart) {
      this.message.set({ ok: false, texte: 'Date de depart obligatoire.' });
      return;
    }
    if (new Date(dateDepart) <= new Date()) {
      this.message.set({ ok: false, texte: 'La date de depart doit etre dans le futur.' });
      return;
    }
    if (!Number.isInteger(nbPlaces) || nbPlaces < 1) {
      this.message.set({ ok: false, texte: 'Nombre de places invalide (au moins 1).' });
      return;
    }
    if (isNaN(prixPlace) || prixPlace < 0) {
      this.message.set({ ok: false, texte: 'Prix par place invalide (positif ou nul).' });
      return;
    }

    this.envoi.set(true);
    this.covoiturageService.creerTrajet({
      conducteurId: cid,
      depart: d,
      destination: dest,
      dateDepart: dateDepart,
      placesDisponibles: nbPlaces,
      prixParPlace: prixPlace
    }).subscribe({
      next: t => {
        this.envoi.set(false);
        this.message.set({ ok: true, texte: 'Trajet cree ! Redirection vers ses details.' });
        setTimeout(() => this.router.navigate(['/covoiturage/trajets', t.id]), 900);
      },
      error: err => {
        this.envoi.set(false);
        this.message.set({
          ok: false,
          texte: messageErreurHttp(err, 'Trajet refuse : verifie le conducteur selectionne.')
        });
      }
    });
  }
}
