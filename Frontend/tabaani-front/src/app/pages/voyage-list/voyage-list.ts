import { Component, OnInit, HostListener, computed, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { VoyageService } from '../../services/voyage.service';
import { Voyage, imageFor, placesRestantes, typeLabel } from '../../models/voyage';

@Component({
  selector: 'app-voyage-list',
  imports: [RouterLink, DatePipe, DecimalPipe],
  templateUrl: './voyage-list.html',
  styleUrls: ['./voyage-list.css']
})
export class VoyageList implements OnInit {

  private voyageService = inject(VoyageService);
  private route = inject(ActivatedRoute);

  voyages = signal<Voyage[]>([]);
  chargement = signal(true);
  erreur = signal<string | null>(null);

  type = signal<string>('');        // '' = tous
  recherche = signal<string>('');

  imageFor = imageFor;
  typeLabel = typeLabel;
  placesRestantes = placesRestantes;

  filtres = computed(() => {
    const t = this.type();
    const r = this.recherche().trim().toLowerCase();
    return this.voyages().filter(v =>
      (!t || v.type === t) &&
      (!r || v.destination.toLowerCase().includes(r) || v.titre.toLowerCase().includes(r)));
  });

  ngOnInit(): void {
    this.route.queryParamMap.subscribe(params => this.type.set(params.get('type') ?? ''));
    this.voyageService.getAll().subscribe({
      next: data => { this.voyages.set(data); this.chargement.set(false); },
      error: () => {
        this.chargement.set(false);
        this.erreur.set("Impossible de charger les voyages. Verifie que la Gateway et le service Voyages sont demarres.");
      }
    });
  }

  onRecherche(event: Event): void {
    this.recherche.set((event.target as HTMLInputElement).value);
  }

  effacerRecherche(){
    this.recherche.set('');
  }

  onType(event: Event): void {
    this.type.set((event.target as HTMLSelectElement).value);
  }

  typesOptions = [
    { value: '', label: 'Tous les types' },
    { value: 'ROADTRIP', label: 'Roadtrips' },
    { value: 'SORTIE_PEDAGOGIQUE', label: 'Sorties pédagogiques' }
  ];

  selectOuvert = signal(false);

  labelType = computed(() =>
    this.typesOptions.find(o => o.value === this.type())?.label ?? 'Tous les types'
  );

  toggleSelect(event: Event) {
    event.stopPropagation();
    this.selectOuvert.update(v => !v);
  }

  choisirType(value: string, event: Event) {
    event.stopPropagation();
    this.type.set(value);
    this.selectOuvert.set(false);
  }

  @HostListener('document:click')
  fermerSelect() {
    this.selectOuvert.set(false);
  }
}
