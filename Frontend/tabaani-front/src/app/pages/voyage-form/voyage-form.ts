import { Component, OnInit, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { from, concatMap, toArray, of } from 'rxjs';
import { VoyageService } from '../../services/voyage.service';
import { CurrentUserService } from '../../services/current-user.service';
import { LieuDisponible } from '../../models/voyage';

interface EtapeForm { lieuId: number; nom: string; adresse?: string; }

@Component({
  selector: 'app-voyage-form',
  imports: [RouterLink],
  templateUrl: './voyage-form.html',
  styleUrl: './voyage-form.css'
})
export class VoyageForm implements OnInit {

  private voyageService = inject(VoyageService);
  private router = inject(Router);
  user = inject(CurrentUserService);

  // Champs du voyage
  titre = signal('');
  description = signal('');
  destination = signal('');
  type = signal<'ROADTRIP' | 'SORTIE_PEDAGOGIQUE'>('ROADTRIP');
  dateDepart = signal('');
  dateRetour = signal('');
  nombrePlaces = signal(10);
  prix = signal(100);
  imageUrl = signal('');

  // Etapes
  lieux = signal<LieuDisponible[]>([]);
  etapes = signal<EtapeForm[]>([]);
  lieuChoisi = signal<number | null>(null);

  enCours = signal(false);
  erreur = signal<string | null>(null);

  ngOnInit(): void {
    this.voyageService.getLieuxDisponibles().subscribe({
      next: l => this.lieux.set(l),
      error: () => this.lieux.set([])
    });
  }

  val(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  ajouterEtape(): void {
    const lieu = this.lieux().find(l => l.id === this.lieuChoisi());
    if (!lieu) return;
    if (this.etapes().some(e => e.lieuId === lieu.id)) return;     // pas de doublon
    this.etapes.update(es => [...es, { lieuId: lieu.id, nom: lieu.nom, adresse: lieu.adresse }]);
    this.lieuChoisi.set(null);
  }

  retirerEtape(index: number): void {
    this.etapes.update(es => es.filter((_, i) => i !== index));
  }

  monter(index: number): void {
    if (index === 0) return;
    this.etapes.update(es => {
      const copie = [...es];
      [copie[index - 1], copie[index]] = [copie[index], copie[index - 1]];
      return copie;
    });
  }

  enregistrer(): void {
    const id = this.user.id();
    if (!id) return;
    if (!this.titre().trim() || !this.destination().trim() || !this.dateDepart() || !this.dateRetour()) {
      this.erreur.set('Titre, destination et dates sont obligatoires.');
      return;
    }
    if (this.dateRetour() < this.dateDepart()) {
      this.erreur.set('La date de retour doit etre apres la date de depart.');
      return;
    }

    this.enCours.set(true);
    this.erreur.set(null);

    this.voyageService.creerVoyage({
      titre: this.titre().trim(),
      description: this.description().trim(),
      destination: this.destination().trim(),
      type: this.type(),
      dateDepart: this.dateDepart(),
      dateRetour: this.dateRetour(),
      nombrePlaces: this.nombrePlaces(),
      prix: this.prix(),
      imageUrl: this.imageUrl().trim() || undefined,
      organisateurId: id
    }).pipe(
      // Puis on cree les etapes une par une, dans l'ordre
      concatMap(voyage => this.etapes().length === 0
        ? of(voyage)
        : from(this.etapes().map((e, i) => ({ ...e, ordre: i + 1 }))).pipe(
            concatMap(e => this.voyageService.ajouterEtape(voyage.id, e)),
            toArray(),
            concatMap(() => of(voyage))
          ))
    ).subscribe({
      next: voyage => this.router.navigate(['/voyages', voyage.id]),
      error: err => {
        this.erreur.set(err.error?.message ?? 'Impossible de creer le voyage.');
        this.enCours.set(false);
      }
    });
  }
}