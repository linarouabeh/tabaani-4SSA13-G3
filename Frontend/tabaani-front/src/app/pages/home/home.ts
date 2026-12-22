import { AfterViewInit, Component, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import Swiper from 'swiper/bundle';
import { VoyageService } from '../../services/voyage.service';
import { Voyage, imageFor, typeLabel } from '../../models/voyage';

@Component({
  selector: 'app-home',
  imports: [RouterLink, DatePipe, DecimalPipe],
  templateUrl: './home.html'
})
export class Home implements OnInit, AfterViewInit, OnDestroy {

  private voyageService = inject(VoyageService);

  voyages = signal<Voyage[]>([]);
  chargement = signal(true);
  erreur = signal<string | null>(null);

  imageFor = imageFor;
  typeLabel = typeLabel;

  private swipers: Swiper[] = [];

  ngOnInit(): void {
    this.voyageService.getAll().subscribe({
      next: data => {
        // On affiche d'abord les voyages publies, puis les autres
        const tries = [...data].sort((a, b) => (a.statut === 'PUBLIE' ? -1 : 1) - (b.statut === 'PUBLIE' ? -1 : 1));
        this.voyages.set(tries.slice(0, 8));
        this.chargement.set(false);
        setTimeout(() => this.initVoyagesSwiper());   // apres l'affichage des cartes
      },
      error: () => {
        this.chargement.set(false);
        this.erreur.set("Impossible de charger les voyages. Verifie que la Gateway et le service Voyages sont demarres.");
      }
    });
  }

  ngAfterViewInit(): void {
    this.swipers.push(new Swiper('.main-swiper', {
      speed: 600,
      loop: true,
      autoplay: { delay: 5000 },
      pagination: { el: '#billboard .swiper-pagination', clickable: true }
    }));
    this.swipers.push(new Swiper('.testimonial-swiper', {
      loop: true,
      navigation: { nextEl: '.swiper-arrow-next', prevEl: '.swiper-arrow-prev' }
    }));
    this.swipers.push(new Swiper('.collection-swiper', {
      spaceBetween: 30,
      pagination: { el: '#collections .swiper-pagination', clickable: true },
      breakpoints: { 0: { slidesPerView: 1 }, 768: { slidesPerView: 2 }, 1200: { slidesPerView: 3 } }
    }));
  }

  private initVoyagesSwiper(): void {
    this.swipers.push(new Swiper('#featured-swiper .swiper', {
      spaceBetween: 30,
      pagination: { el: '#featured-swiper .swiper-pagination', clickable: true },
      breakpoints: { 0: { slidesPerView: 1 }, 768: { slidesPerView: 3 }, 1200: { slidesPerView: 4 } }
    }));
  }

  ngOnDestroy(): void {
    this.swipers.forEach(s => s.destroy(true, true));
  }
}