import { AuthService } from '../../auth/auth.service';
import { Component, OnInit, computed, inject, input, model, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { LieuService } from '../../services/lieu.service';
import { PassagerProfilService } from '../../services/passager-profil.service';
import { Avis } from '../../models/lieu';
import { messageErreurHttp } from '../../models/covoiturage';

/** Bloc Avis de la page de detail d'un lieu : liste, ajout, modification, suppression. */
@Component({
  selector: 'app-lieu-avis',
  imports: [DatePipe, DecimalPipe],
  templateUrl: './lieu-avis.html',
  styleUrl: './lieu-avis.css'
})
export class LieuAvis implements OnInit {

  private lieuService = inject(LieuService);
  readonly authService = inject(AuthService);
  private profilService = inject(PassagerProfilService);

  lieuId = input.required<number>();
  avis = model<Avis[]>([]);

  erreur = signal<string | null>(null);
  envoi = signal(false);
  enEdition = signal<Avis | null>(null);   // null = ajout
  message = signal<{ ok: boolean; texte: string } | null>(null);

  moyenne = computed(() => {
    const liste = this.avis();
    return liste.length ? liste.reduce((somme, a) => somme + a.note, 0) / liste.length : null;
  });

  ngOnInit(): void {
    this.lieuService.listerAvis(this.lieuId()).subscribe({
      next: data => this.avis.set(data),
      error: () => this.erreur.set('Impossible de charger les avis.')
    });
  }

  /** Libelle de l'auteur : nom du profil si connu, sinon texte neutre sans identifiant. */
  auteurLabel(a: Avis): string {
    return this.profilService.nomComplet(Number(a.auteurId)) ?? 'Visiteur du lieu';
  }

  /** Remplit le formulaire avec l'avis a modifier (null = retour a l'ajout). */
  editer(a: Avis | null, note: HTMLSelectElement, commentaire: HTMLInputElement): void {
    this.enEdition.set(a);
    this.message.set(null);
    note.value = String(a?.note ?? 5);
    commentaire.value = a?.commentaire ?? '';
    if (a) { commentaire.focus(); }
  }

  /**
   * Ajout par nom + prenom, comme pour les evaluations de trajets : le profil
   * predefini fournit l'auteurId envoye au Backend. L'auteur n'est pas modifiable.
   */
  enregistrer(nom: string, prenom: string, note: HTMLSelectElement, commentaire: HTMLInputElement): void {
    const texte = commentaire.value.trim();
    const existant = this.enEdition();
    const profil = existant ? undefined : this.profilService.trouver(nom, prenom);

    if (!existant && !profil) {
      this.message.set({ ok: false, texte: 'Nom inconnu : verifie ton prenom et ton nom.' });
      return;
    }
    if (!texte) {
      this.message.set({ ok: false, texte: 'Commentaire obligatoire.' });
      return;
    }

    const contenu = { note: Number(note.value), commentaire: texte };
    this.envoi.set(true);
    (existant
      ? this.lieuService.modifierAvis(this.lieuId(), existant.id, contenu)
      : this.lieuService.ajouterAvis(this.lieuId(), { ...contenu, auteurId: String(profil!.utilisateurId) })
    ).subscribe({
      next: a => {
        this.envoi.set(false);
        this.avis.update(liste => existant ? liste.map(x => x.id === a.id ? a : x) : [...liste, a]);
        this.editer(null, note, commentaire);
        this.message.set({ ok: true, texte: existant ? 'Avis modifie.' : 'Merci pour ton avis, ' + profil!.prenom + ' !' });
      },
      error: err => {
        this.envoi.set(false);
        this.message.set({ ok: false, texte: messageErreurHttp(err, 'Avis refuse.') });
      }
    });
  }

  supprimer(a: Avis): void {
    if (!this.authService.isAdmin()) {
      this.message.set({ ok: false, texte: 'Acces refuse : cette action est reservee aux administrateurs.' });
      return;
    }

    if (!window.confirm('Supprimer cet avis ?')) { return; }
    this.lieuService.supprimerAvis(this.lieuId(), a.id).subscribe({
      next: () => {
        this.avis.update(liste => liste.filter(x => x.id !== a.id));
        this.message.set({ ok: true, texte: 'Avis supprime.' });
      },
      error: err => this.message.set({ ok: false, texte: messageErreurHttp(err, 'Suppression refusee.') })
    });
  }
}
