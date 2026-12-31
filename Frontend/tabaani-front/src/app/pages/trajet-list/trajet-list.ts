import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { CovoiturageService } from '../../services/covoiturage.service';
import { PassagerProfilService } from '../../services/passager-profil.service';
import { StatutTrajet, Trajet, imageForTrajet, statutTrajetLabel, libellePlaces, libellePrix } from '../../models/covoiturage';

/** DEFAUT = trajets programmes, futurs, avec places ; '' = tous les statuts. */
type FiltreStatut = 'DEFAUT' | '' | StatutTrajet;

@Component({
  selector: 'app-trajet-list',
  imports: [RouterLink, DatePipe],
  templateUrl: './trajet-list.html',
  styleUrl: './trajet-list.css'
})
export class TrajetList implements OnInit {

  private covoiturageService = inject(CovoiturageService);
  private profilService = inject(PassagerProfilService);
  private route = inject(ActivatedRoute);

  trajets = signal<Trajet[]>([]);
  chargement = signal(true);
  erreur = signal<string | null>(null);

  depart = signal('');
  destination = signal('');
  date = signal('');                        // AAAA-MM-JJ ou vide
  statut = signal<FiltreStatut>('DEFAUT'); // affichage par defaut : trajets reservables

  imageForTrajet = imageForTrajet;
  statutTrajetLabel = statutTrajetLabel;
  libellePlaces = libellePlaces;
  libellePrix = libellePrix;

  /** Libelle du conducteur : nom du profil de test si connu, sinon texte neutre sans identifiant. */
  conducteurLabel(t: Trajet): string {
    return this.profilService.nomComplet(t.conducteur?.utilisateurId)
      ?? 'Conducteur du trajet';
  }

  /**
   * Pas d'endpoint de recherche dedie dans le Backend : la liste complete est
   * recuperee puis filtree cote client. Par defaut, seuls les trajets
   * PROGRAMME, a depart futur et avec au moins une place disponible sont
   * affiches ; les autres statuts restent consultables via le filtre.
   */
  filtres = computed(() => {
    const maintenant = Date.now();
    const d = this.depart().trim().toLowerCase();
    const dest = this.destination().trim().toLowerCase();
    const date = this.date();
    const s = this.statut();

    let resultat = this.trajets();
    if (s === 'DEFAUT') {
      resultat = resultat.filter(t =>
        t.statut === 'PROGRAMME' &&
        new Date(t.dateDepart).getTime() >= maintenant &&
        t.placesDisponibles > 0);
    } else if (s !== '') {
      resultat = resultat.filter(t => t.statut === s);
    }

    return resultat
      .filter(t =>
        (!d || t.depart.toLowerCase().includes(d)) &&
        (!dest || t.destination.toLowerCase().includes(dest)) &&
        (!date || t.dateDepart.startsWith(date)))
      .sort((a, b) => a.dateDepart.localeCompare(b.dateDepart));   // depart le plus proche d'abord
  });

  ngOnInit(): void {
    this.route.queryParamMap.subscribe(params => {
      this.depart.set(params.get('depart') ?? '');
      this.destination.set(params.get('destination') ?? '');
      this.date.set(params.get('date') ?? '');
      const statutParam = params.get('statut');
      if (statutParam) { this.statut.set(statutParam as FiltreStatut); }
    });
    this.covoiturageService.listerTrajets().subscribe({
      next: data => { this.trajets.set(data); this.chargement.set(false); },
      error: err => {
        this.chargement.set(false);
        this.erreur.set(err?.status === 0
          ? 'Service momentanement indisponible. Reessaie dans un instant.'
          : 'Impossible de charger les trajets.');
      }
    });
  }

  onDepart(event: Event): void {
    this.depart.set((event.target as HTMLInputElement).value);
  }

  onDestination(event: Event): void {
    this.destination.set((event.target as HTMLInputElement).value);
  }

  onDate(event: Event): void {
    this.date.set((event.target as HTMLInputElement).value);
  }

  onStatut(event: Event): void {
    this.statut.set(((event.target as HTMLSelectElement).value || '') as FiltreStatut);
  }
}
