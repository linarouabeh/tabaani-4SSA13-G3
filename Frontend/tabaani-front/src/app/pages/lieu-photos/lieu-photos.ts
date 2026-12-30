import { AuthService } from '../../auth/auth.service';
import { Component, OnInit, computed, inject, input, model, signal } from '@angular/core';
import { LieuService } from '../../services/lieu.service';
import { Photo } from '../../models/lieu';
import { messageErreurHttp } from '../../models/covoiturage';

/** Bloc Photos de la page de detail d'un lieu : galerie, ajout, modification, suppression. */
@Component({
  selector: 'app-lieu-photos',
  templateUrl: './lieu-photos.html',
  styleUrl: './lieu-photos.css',
})
export class LieuPhotos implements OnInit {
  private lieuService = inject(LieuService);
  readonly authService = inject(AuthService);

  lieuId = input.required<number>();
  photos = model<Photo[]>([]);

  choisieId = signal<number | null>(null); // miniature cliquee (null = premiere photo)

  /** Photo affichee en grand : celle qui est choisie, sinon la premiere. */
  affichee = computed<Photo | undefined>(
    () => this.photos().find((p) => p.id === this.choisieId()) ?? this.photos()[0],
  );

  erreur = signal<string | null>(null);
  envoi = signal(false);
  enEdition = signal<Photo | null>(null); // null = ajout
  message = signal<{ ok: boolean; texte: string } | null>(null);

  ngOnInit(): void {
    this.lieuService.listerPhotos(this.lieuId()).subscribe({
      next: (data) => this.photos.set(data),
      error: () => this.erreur.set('Impossible de charger les photos.'),
    });
  }

  /** Remplit le formulaire avec la photo a modifier (null = retour a l'ajout). */
  editer(p: Photo | null, url: HTMLInputElement, legende: HTMLInputElement): void {
    this.enEdition.set(p);
    this.message.set(null);
    url.value = p?.url ?? '';
    legende.value = p?.legende ?? '';
    if (p) {
      url.focus();
    }
  }

  enregistrer(url: HTMLInputElement, legende: HTMLInputElement): void {
    const adresse = url.value.trim();
    if (!/^https?:\/\/\S+$/i.test(adresse)) {
      this.message.set({
        ok: false,
        texte: 'Adresse de la photo invalide (elle doit commencer par http:// ou https://).',
      });
      return;
    }
    const existante = this.enEdition();
    const payload = { url: adresse, legende: legende.value.trim() || undefined };

    this.envoi.set(true);
    (existante
      ? this.lieuService.modifierPhoto(this.lieuId(), existante.id, payload)
      : this.lieuService.ajouterPhoto(this.lieuId(), payload)
    ).subscribe({
      next: (p) => {
        this.envoi.set(false);
        this.photos.update((liste) =>
          existante ? liste.map((x) => (x.id === p.id ? p : x)) : [...liste, p],
        );
        this.choisieId.set(p.id);
        this.editer(null, url, legende);
        this.message.set({ ok: true, texte: existante ? 'Photo modifiee.' : 'Photo ajoutee.' });
      },
      error: (err) => {
        this.envoi.set(false);
        this.message.set({ ok: false, texte: messageErreurHttp(err, 'Enregistrement refuse.') });
      },
    });
  }

  supprimer(p: Photo): void {
    if (!this.authService.isAdmin()) {
      this.message.set({ ok: false, texte: 'Acces refuse : cette action est reservee aux administrateurs.' });
      return;
    }

    if (!window.confirm('Supprimer cette photo ?')) {
      return;
    }
    this.lieuService.supprimerPhoto(this.lieuId(), p.id).subscribe({
      next: () => {
        this.photos.update((liste) => liste.filter((x) => x.id !== p.id));
        this.message.set({ ok: true, texte: 'Photo supprimee.' });
      },
      error: (err) =>
        this.message.set({ ok: false, texte: messageErreurHttp(err, 'Suppression refusee.') }),
    });
  }
}
