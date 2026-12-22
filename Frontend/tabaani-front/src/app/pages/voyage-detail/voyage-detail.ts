import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { VoyageService } from '../../services/voyage.service';
import { Voyage, imageFor, placesRestantes, typeLabel } from '../../models/voyage';

@Component({
  selector: 'app-voyage-detail',
  imports: [RouterLink, DatePipe, DecimalPipe],
  templateUrl: './voyage-detail.html'
})
export class VoyageDetail implements OnInit {

  private voyageService = inject(VoyageService);
  private route = inject(ActivatedRoute);

  voyage = signal<Voyage | null>(null);
  erreur = signal<string | null>(null);
  message = signal<{ ok: boolean; texte: string } | null>(null);

  imageFor = imageFor;
  typeLabel = typeLabel;
  placesRestantes = placesRestantes;

  ngOnInit(): void {
    this.route.paramMap.subscribe(params => this.charger(Number(params.get('id'))));
  }

  charger(id: number): void {
    this.voyageService.getById(id).subscribe({
      next: v => this.voyage.set(v),
      error: err => this.erreur.set(err.status === 404 ? 'Ce voyage n\'existe pas.' : 'Impossible de charger le voyage.')
    });
  }

  inscrire(utilisateurId: string): void {
    const v = this.voyage();
    const id = Number(utilisateurId);
    if (!v || !id) {
      this.message.set({ ok: false, texte: 'Entre ton identifiant utilisateur.' });
      return;
    }
    this.voyageService.inscrire(v.id, id).subscribe({
      next: () => {
        this.message.set({ ok: true, texte: 'Inscription reussie !' });
        this.charger(v.id);   // met a jour les places restantes
      },
      error: err => this.message.set({ ok: false, texte: err.error?.message ?? 'Erreur lors de l\'inscription.' })
    });
  }
}
