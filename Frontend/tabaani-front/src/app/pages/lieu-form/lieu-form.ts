import { Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { forkJoin, of } from 'rxjs';
import { LieuService } from '../../services/lieu.service';
import { Categorie, Lieu, Tag } from '../../models/lieu';
import { messageErreurHttp } from '../../models/covoiturage';

/** Formulaire commun a l'ajout (/lieux/ajouter) et a la modification (/lieux/:id/modifier). */
@Component({
  selector: 'app-lieu-form',
  imports: [RouterLink],
  templateUrl: './lieu-form.html'
})
export class LieuForm implements OnInit {

  private lieuService = inject(LieuService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);

  lieu = signal<Lieu | null>(null);            // null = ajout
  categories = signal<Categorie[]>([]);
  tags = signal<Tag[]>([]);
  tagsChoisis = signal<number[]>([]);
  chargement = signal(true);
  erreur = signal<string | null>(null);
  envoi = signal(false);
  message = signal<{ ok: boolean; texte: string } | null>(null);

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    forkJoin({
      categories: this.lieuService.listerCategories(),
      tags: this.lieuService.listerTags(),
      lieu: id === null ? of(null) : this.lieuService.lieuParId(Number(id))
    }).subscribe({
      next: ({ categories, tags, lieu }) => {
        this.categories.set(categories);
        this.tags.set(tags);
        this.lieu.set(lieu);
        this.tagsChoisis.set(lieu?.tags.map(t => t.id) ?? []);
        this.chargement.set(false);
      },
      error: err => {
        this.chargement.set(false);
        this.erreur.set(err?.status === 404
          ? 'Ce lieu n\'existe pas.'
          : 'Impossible de charger le formulaire.');
      }
    });
  }

  basculerTag(id: number): void {
    this.tagsChoisis.update(liste => liste.includes(id) ? liste.filter(t => t !== id) : [...liste, id]);
  }

  enregistrer(nom: string, categorieId: string, adresse: string,
              latitude: string, longitude: string, description: string): void {
    const n = nom.trim();
    const cid = Number(categorieId);
    const lat = Number(latitude);
    const lon = Number(longitude);

    // Validations cote client (le Backend revalide tout)
    if (!n) {
      this.message.set({ ok: false, texte: 'Nom du lieu obligatoire.' });
      return;
    }
    if (!cid) {
      this.message.set({ ok: false, texte: 'Selectionne une categorie.' });
      return;
    }
    if (!latitude.trim() || isNaN(lat) || lat < -90 || lat > 90) {
      this.message.set({ ok: false, texte: 'Latitude invalide (entre -90 et 90).' });
      return;
    }
    if (!longitude.trim() || isNaN(lon) || lon < -180 || lon > 180) {
      this.message.set({ ok: false, texte: 'Longitude invalide (entre -180 et 180).' });
      return;
    }

    const payload = {
      nom: n,
      description: description.trim() || undefined,
      adresse: adresse.trim() || undefined,
      latitude: lat,
      longitude: lon,
      categorieId: cid,
      tagIds: this.tagsChoisis()
    };
    const existant = this.lieu();

    this.envoi.set(true);
    (existant
      ? this.lieuService.modifierLieu(existant.id, payload)
      : this.lieuService.creerLieu(payload)
    ).subscribe({
      next: l => {
        this.message.set({
          ok: true,
          texte: (existant ? 'Lieu modifie !' : 'Lieu ajoute !') + ' Redirection vers ses details.'
        });
        setTimeout(() => this.router.navigate(['/lieux', l.id]), 900);
      },
      error: err => {
        this.envoi.set(false);
        this.message.set({ ok: false, texte: messageErreurHttp(err, 'Enregistrement refuse.') });
      }
    });
  }
}
