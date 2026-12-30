import { Component, OnInit, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { LieuService } from '../../services/lieu.service';
import { Lieu, imageForLieu } from '../../models/lieu';

/** Bloc "Lieux similaires" de la page de detail : meme categorie ou tags en commun. */
@Component({
  selector: 'app-lieu-similaires',
  imports: [RouterLink],
  templateUrl: './lieu-similaires.html',
  styleUrl: './lieu-similaires.css',
})
export class LieuSimilaires implements OnInit {
  private lieuService = inject(LieuService);

  lieu = input.required<Lieu>();

  similaires = signal<Lieu[]>([]);
  photos = signal<Record<number, string>>({}); // id du lieu -> adresse de sa premiere photo

  ngOnInit(): void {
    this.lieuService.listerLieux().subscribe({
      next: (data) => {
        const choisis = data
          .filter((l) => l.id !== this.lieu().id && this.score(l) > 0)
          .sort((a, b) => this.score(b) - this.score(a))
          .slice(0, 3);
        this.similaires.set(choisis);
        choisis.forEach((l) => this.chargerPhoto(l));
      },
      error: () => {}, // bloc secondaire : la page reste utilisable sans lui
    });
  }

  /** Meme categorie = 2 points, chaque tag en commun = 1 point. */
  private score(l: Lieu): number {
    const tags = this.lieu().tags.map((t) => t.id);
    const communs = l.tags.filter((t) => tags.includes(t.id)).length;
    return (l.categorie.id === this.lieu().categorie.id ? 2 : 0) + communs;
  }

  private chargerPhoto(l: Lieu): void {
    this.lieuService.listerPhotos(l.id).subscribe({
      next: (photos) => {
        if (photos.length) {
          this.photos.update((p) => ({ ...p, [l.id]: photos[0].url }));
        }
      },
      error: () => {}, // la carte garde l'image d'illustration
    });
  }

  image(l: Lieu): string {
    return this.photos()[l.id] ?? imageForLieu(l);
  }

  /** Adresse de photo invalide : retour a l'image d'illustration. */
  photoIllisible(l: Lieu): void {
    this.photos.update(({ [l.id]: _, ...reste }) => reste);
  }
}
