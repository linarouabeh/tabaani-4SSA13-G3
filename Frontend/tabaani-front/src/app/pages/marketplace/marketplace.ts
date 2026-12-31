import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import { AuthService } from '../../auth/auth.service';
import { CurrentUserService } from '../../services/current-user.service';

interface Categorie { id: number; name: string; }
interface Materiel { id: number; name: string; description: string; pricePerDay: number; depositAmount: number; category?: Categorie; }
interface Reservation { id: number; status: string; startDate: string; endDate: string; totalAmount: number; gear: Materiel; }
interface Conseil { gear: Materiel; estimatedCost: number; }

const API = '/api/marketplace';

@Component({
  selector: 'app-marketplace',
  imports: [FormsModule],
  templateUrl: './marketplace.html',
  styleUrl: './marketplace.css'
})
export class Marketplace {
  private http = inject(HttpClient);
  private auth = inject(AuthService);
  private compte = inject(CurrentUserService);
  connecte = this.auth.isAuthenticated;
  admin = this.auth.isAdmin;

  materiels = signal<Materiel[]>([]);
  categories = signal<Categorie[]>([]);
  reservations = signal<Reservation[]>([]);
  conseils = signal<Conseil[]>([]);
  message = signal('');

  // Numero stable derive du compte Keycloak, comme pour les Voyages
  userId = this.compte.id() ?? 1;
  recherche = '';
  debut = new Date().toLocaleDateString('en-CA');
  fin = this.debut;
  voyage = 1;
  categorie = '';
  nouveau = { name: '', description: '', pricePerDay: 10, categoryId: 0 };

  constructor() {
    if (this.connecte()) this.charger();
  }

  login(): void { this.compte.connecter(); }

  charger(): void {
    this.chercher();
    this.lire<Categorie[]>('/categories', v => this.categories.set(v));
    this.lire<Reservation[]>(`/reservations?renterId=${this.userId}`, v => this.reservations.set(v));
  }

  chercher(): void {
    this.lire<Materiel[]>(`/gears?keyword=${encodeURIComponent(this.recherche)}`, v => this.materiels.set(v));
  }

  publier(): void {
    const { categoryId, ...g } = this.nouveau;
    this.envoyer(this.http.post(`${API}/gears`, { ...g, ownerId: this.userId, category: { id: categoryId } }), 'Annonce publiée');
  }

  reserver(m: Materiel): void {
    this.envoyer(this.http.post(`${API}/reservations`,
      { gearId: m.id, renterId: this.userId, startDate: this.debut, endDate: this.fin }), 'Réservation enregistrée');
  }

  annuler(r: Reservation): void {
    this.envoyer(this.http.delete(`${API}/reservations/${r.id}`), 'Réservation annulée');
  }

  rendre(r: Reservation): void {
    this.envoyer(this.http.post(`${API}/reservations/${r.id}/return`, { condition: 'GOOD' }), 'Matériel rendu');
  }

  noter(r: Reservation, rating: string): void {
    this.envoyer(this.http.post(`${API}/reviews`, { reviewerId: this.userId, rating: +rating, gear: { id: r.gear.id } }), 'Avis publié');
  }

  recommander(): void {
    this.lire<Conseil[]>(`/gears/recommendations?tripId=${this.voyage}&userId=${this.userId}`, v => {
      this.conseils.set(v);
      this.message.set(v.length ? '' : 'Aucun matériel conseillé pour ce voyage');
    });
  }

  ajouterCategorie(): void {
    this.envoyer(this.http.post(`${API}/categories`, { name: this.categorie }), 'Catégorie ajoutée');
  }

  supprimer(m: Materiel): void {
    this.envoyer(this.http.delete(`${API}/gears/${m.id}`), 'Annonce supprimée');
  }

  private lire<T>(url: string, ok: (v: T) => void): void {
    this.http.get<T>(API + url).subscribe({ next: ok, error: e => this.echec(e) });
  }

  private envoyer(appel: Observable<unknown>, succes: string): void {
    appel.subscribe({ next: () => { this.message.set(succes); this.charger(); }, error: e => this.echec(e) });
  }

  private echec(e: HttpErrorResponse): void {
    this.message.set(e.status === 403 ? 'Action refusée pour votre rôle ou votre compte (403)'
      : e.error?.message ?? `Erreur ${e.status} : vérifiez que les services sont démarrés`);
  }
}
