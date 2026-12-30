import { Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { LieuService } from '../../services/lieu.service';
import { Avis, Lieu, Photo, imageForLieu } from '../../models/lieu';
import { messageErreurHttp } from '../../models/covoiturage';
import { LieuPhotos } from '../lieu-photos/lieu-photos';
import { LieuAvis } from '../lieu-avis/lieu-avis';

@Component({
  selector: 'app-lieu-detail',
  imports: [RouterLink, LieuPhotos, LieuAvis],
  templateUrl: './lieu-detail.html',
  styleUrl: './lieu-detail.css'
})
export class LieuDetail implements OnInit {

  private lieuService = inject(LieuService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);

  lieu = signal<Lieu | null>(null);
  photos = signal<Photo[]>([]);      // alimentes par les blocs Photos et Avis
  avis = signal<Avis[]>([]);
  erreur = signal<string | null>(null);
  message = signal<{ ok: boolean; texte: string } | null>(null);
  suppression = signal(false);

  imageForLieu = imageForLieu;

  ngOnInit(): void {
    this.route.paramMap.subscribe(params => this.charger(Number(params.get('id'))));
  }

  charger(id: number): void {
    this.lieuService.lieuParId(id).subscribe({
      next: l => this.lieu.set(l),
      error: err => this.erreur.set(err?.status === 404
        ? 'Ce lieu n\'existe pas.'
        : 'Impossible de charger le lieu.')
    });
  }

  supprimer(l: Lieu): void {
    // Le Backend refuse de supprimer un lieu encore reference par des photos ou des avis.
    if (this.photos().length || this.avis().length) {
      this.message.set({ ok: false, texte: 'Supprime d\'abord les photos et les avis de ce lieu.' });
      return;
    }
    const confirme = window.confirm('Supprimer le lieu "' + l.nom + '" ? Cette action est definitive.');
    if (!confirme) { return; }
    this.suppression.set(true);
    this.lieuService.supprimerLieu(l.id).subscribe({
      next: () => this.router.navigate(['/lieux']),
      error: err => {
        this.suppression.set(false);
        this.message.set({ ok: false, texte: messageErreurHttp(err, 'Suppression impossible.') });
      }
    });
  }
}
