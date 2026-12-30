import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { LieuService } from '../../services/lieu.service';
import { Categorie } from '../../models/lieu';
import { messageErreurHttp } from '../../models/covoiturage';
import { AuthService } from '../../auth/auth.service';

@Component({
  selector: 'app-categorie-list',
  imports: [RouterLink],
  templateUrl: './categorie-list.html',
  styleUrl: './categorie-list.css',
})
export class CategorieList implements OnInit {
  private lieuService = inject(LieuService);

  readonly authService = inject(AuthService);

  categories = signal<Categorie[]>([]);
  chargement = signal(true);
  erreur = signal<string | null>(null);
  envoi = signal(false);
  enEdition = signal<Categorie | null>(null);
  message = signal<{ ok: boolean; texte: string } | null>(null);

  ngOnInit(): void {
    this.lieuService.listerCategories().subscribe({
      next: (data) => {
        this.categories.set(data);
        this.chargement.set(false);
      },
      error: (err) => {
        this.chargement.set(false);
        this.erreur.set(
          err?.status === 0
            ? 'Service momentanement indisponible. Reessaie dans un instant.'
            : 'Impossible de charger les categories.',
        );
      },
    });
  }

  /** Remplit le formulaire avec la categorie a modifier. */
  editer(c: Categorie | null, nom: HTMLInputElement, description: HTMLInputElement): void {
    this.enEdition.set(c);
    this.message.set(null);

    nom.value = c?.nom ?? '';
    description.value = c?.description ?? '';

    if (c) {
      nom.focus();
    }
  }

  enregistrer(nom: HTMLInputElement, description: HTMLInputElement): void {
    const n = nom.value.trim();

    if (!n) {
      this.message.set({
        ok: false,
        texte: 'Nom de la categorie obligatoire.',
      });

      return;
    }

    const existante = this.enEdition();

    const payload = {
      nom: n,
      description: description.value.trim() || undefined,
    };

    this.envoi.set(true);

    (existante
      ? this.lieuService.modifierCategorie(existante.id, payload)
      : this.lieuService.creerCategorie(payload)
    ).subscribe({
      next: (c) => {
        this.envoi.set(false);

        this.categories.update((liste) =>
          existante ? liste.map((x) => (x.id === c.id ? c : x)) : [...liste, c],
        );

        this.editer(null, nom, description);

        this.message.set({
          ok: true,
          texte: 'Categorie "' + c.nom + '" ' + (existante ? 'modifiee.' : 'creee.'),
        });
      },

      error: (err) => {
        this.envoi.set(false);

        this.message.set({
          ok: false,
          texte: messageErreurHttp(err, 'Enregistrement refuse.'),
        });
      },
    });
  }

  /** Suppression reservee aux administrateurs. */
  supprimer(c: Categorie): void {
    if (!this.authService.isAdmin()) {
      this.message.set({
        ok: false,
        texte: 'Acces refuse : cette action est reservee aux administrateurs.',
      });

      return;
    }

    const confirme = window.confirm('Supprimer la categorie "' + c.nom + '" ?');

    if (!confirme) {
      return;
    }

    this.lieuService.supprimerCategorie(c.id).subscribe({
      next: () => {
        this.categories.update((liste) => liste.filter((x) => x.id !== c.id));

        this.message.set({
          ok: true,
          texte: 'Categorie "' + c.nom + '" supprimee.',
        });
      },

      error: (err) =>
        this.message.set({
          ok: false,
          texte: messageErreurHttp(
            err,
            'Suppression refusee : cette categorie est encore utilisee par un lieu.',
          ),
        }),
    });
  }
}
