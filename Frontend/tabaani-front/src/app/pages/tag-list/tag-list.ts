import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { LieuService } from '../../services/lieu.service';
import { Tag } from '../../models/lieu';
import { messageErreurHttp } from '../../models/covoiturage';
import { AuthService } from '../../auth/auth.service';

@Component({
  selector: 'app-tag-list',
  imports: [RouterLink],
  templateUrl: './tag-list.html',
  styleUrl: '../categorie-list/categorie-list.css',
})
export class TagList implements OnInit {
  private lieuService = inject(LieuService);

  readonly authService = inject(AuthService);

  tags = signal<Tag[]>([]);
  chargement = signal(true);
  erreur = signal<string | null>(null);
  envoi = signal(false);
  enEdition = signal<Tag | null>(null);
  message = signal<{ ok: boolean; texte: string } | null>(null);

  ngOnInit(): void {
    this.lieuService.listerTags().subscribe({
      next: (data) => {
        this.tags.set(data);
        this.chargement.set(false);
      },
      error: (err) => {
        this.chargement.set(false);
        this.erreur.set(
          err?.status === 0
            ? 'Service momentanement indisponible. Reessaie dans un instant.'
            : 'Impossible de charger les tags.',
        );
      },
    });
  }

  /** Remplit le formulaire avec le tag a modifier. */
  editer(t: Tag | null, nom: HTMLInputElement): void {
    this.enEdition.set(t);
    this.message.set(null);
    nom.value = t?.nom ?? '';

    if (t) {
      nom.focus();
    }
  }

  enregistrer(nom: HTMLInputElement): void {
    const n = nom.value.trim();

    if (!n) {
      this.message.set({
        ok: false,
        texte: 'Nom du tag obligatoire.',
      });
      return;
    }

    const existant = this.enEdition();

    this.envoi.set(true);

    (existant
      ? this.lieuService.modifierTag(existant.id, n)
      : this.lieuService.creerTag(n)
    ).subscribe({
      next: (t) => {
        this.envoi.set(false);

        this.tags.update((liste) =>
          existant ? liste.map((x) => (x.id === t.id ? t : x)) : [...liste, t],
        );

        this.editer(null, nom);

        this.message.set({
          ok: true,
          texte: 'Tag "' + t.nom + '" ' + (existant ? 'modifie.' : 'cree.'),
        });
      },

      error: (err) => {
        this.envoi.set(false);

        this.message.set({
          ok: false,
          texte: messageErreurHttp(err, 'Un tag porte deja ce nom.'),
        });
      },
    });
  }

  /** Suppression reservee aux administrateurs. */
  supprimer(t: Tag): void {
    if (!this.authService.isAdmin()) {
      this.message.set({
        ok: false,
        texte: 'Acces refuse : cette action est reservee aux administrateurs.',
      });

      return;
    }

    const confirme = window.confirm('Supprimer le tag "' + t.nom + '" ?');

    if (!confirme) {
      return;
    }

    this.lieuService.supprimerTag(t.id).subscribe({
      next: () => {
        this.tags.update((liste) => liste.filter((x) => x.id !== t.id));

        this.message.set({
          ok: true,
          texte: 'Tag "' + t.nom + '" supprime.',
        });
      },

      error: (err) =>
        this.message.set({
          ok: false,
          texte: messageErreurHttp(
            err,
            'Suppression refusee : ce tag est encore associe a un lieu.',
          ),
        }),
    });
  }
}
