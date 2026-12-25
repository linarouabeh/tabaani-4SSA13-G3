import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { LieuService } from '../../services/lieu.service';
import { Categorie, Lieu, Tag, imageForLieu } from '../../models/lieu';

@Component({
  selector: 'app-lieu-list',
  imports: [RouterLink, DecimalPipe],
  templateUrl: './lieu-list.html',
  styleUrl: './lieu-list.css',
})
export class LieuList implements OnInit {
  private lieuService = inject(LieuService);
  private route = inject(ActivatedRoute);

  lieux = signal<Lieu[]>([]);
  categories = signal<Categorie[]>([]);
  tags = signal<Tag[]>([]);
  photos = signal<Record<number, string>>({}); // id du lieu -> adresse de sa premiere photo
  notes = signal<Record<number, { moyenne: number; total: number }>>({}); // id du lieu -> note de ses avis
  chargement = signal(true);
  erreur = signal<string | null>(null);

  recherche = signal('');
  categorieId = signal<number | null>(null); // null = toutes les categories
  tagId = signal<number | null>(null); // null = tous les tags
  mieuxNotes = signal(false); // false = ordre du Backend

  /** Premiere photo du lieu, sinon image d'illustration du template. */
  imageCarte(l: Lieu): string {
    return this.photos()[l.id] ?? imageForLieu(l);
  }

  /**
   * Pas d'endpoint de recherche dedie dans le Backend : la liste complete est
   * recuperee puis filtree cote client.
   */
  filtres = computed(() => {
    const r = this.recherche().trim().toLowerCase();
    const c = this.categorieId();
    const t = this.tagId();
    const resultat = this.lieux().filter(
      (l) =>
        (!r || l.nom.toLowerCase().includes(r) || (l.adresse ?? '').toLowerCase().includes(r)) &&
        (c === null || l.categorie.id === c) &&
        (t === null || l.tags.some((tag) => tag.id === t)),
    );
    if (!this.mieuxNotes()) {
      return resultat;
    }
    // Meilleure moyenne d'abord, puis le plus grand nombre d'avis ; sans avis = a la fin.
    const n = this.notes();
    return resultat.sort(
      (a, b) =>
        (n[b.id]?.moyenne ?? 0) - (n[a.id]?.moyenne ?? 0) ||
        (n[b.id]?.total ?? 0) - (n[a.id]?.total ?? 0),
    );
  });

  ngOnInit(): void {
    this.route.queryParamMap.subscribe((params) => {
      this.categorieId.set(Number(params.get('categorie')) || null);
      this.tagId.set(Number(params.get('tag')) || null);
    });
    this.lieuService.listerLieux().subscribe({
      next: (data) => {
        this.lieux.set(data);
        this.chargement.set(false);
        this.chargerPhotos(data);
        this.chargerNotes(data);
      },
      error: (err) => {
        this.chargement.set(false);
        this.erreur.set(
          err?.status === 0
            ? 'Service momentanement indisponible. Reessaie dans un instant.'
            : 'Impossible de charger les lieux.',
        );
      },
    });
    this.lieuService.listerCategories().subscribe({
      next: (data) => this.categories.set(data),
      error: () => this.categories.set([]),
    });
    this.lieuService.listerTags().subscribe({
      next: (data) => this.tags.set(data),
      error: () => this.tags.set([]),
    });
  }

  /** GET /api/lieux ne renvoie pas les photos : une requete par lieu. */
  private chargerPhotos(lieux: Lieu[]): void {
    lieux.forEach((l) =>
      this.lieuService.listerPhotos(l.id).subscribe({
        next: (photos) => {
          if (photos.length) {
            this.photos.update((p) => ({ ...p, [l.id]: photos[0].url }));
          }
        },
        error: () => {}, // la carte garde l'image d'illustration
      }),
    );
  }

  /** GET /api/lieux ne renvoie pas les notes : la moyenne est calculee avec les avis de chaque lieu. */
  private chargerNotes(lieux: Lieu[]): void {
    lieux.forEach((l) =>
      this.lieuService.listerAvis(l.id).subscribe({
        next: (avis) => {
          const total = avis.length;
          const moyenne = total ? avis.reduce((somme, a) => somme + a.note, 0) / total : 0;
          this.notes.update((n) => ({ ...n, [l.id]: { moyenne, total } }));
        },
        error: () => {}, // la carte s'affiche sans note
      }),
    );
  }

  /** Adresse de photo invalide : retour a l'image d'illustration. */
  photoIllisible(l: Lieu): void {
    this.photos.update(({ [l.id]: _, ...reste }) => reste);
  }

  onRecherche(event: Event): void {
    this.recherche.set((event.target as HTMLInputElement).value);
  }

  onCategorie(event: Event): void {
    this.categorieId.set(Number((event.target as HTMLSelectElement).value) || null);
  }

  onTag(event: Event): void {
    this.tagId.set(Number((event.target as HTMLSelectElement).value) || null);
  }

  onTri(event: Event): void {
    this.mieuxNotes.set((event.target as HTMLSelectElement).value === 'note');
  }
}
