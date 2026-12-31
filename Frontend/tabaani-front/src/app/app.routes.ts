import { Routes } from '@angular/router';

import { Home } from './pages/home/home';

// Voyages & Sorties pedagogiques
import { VoyageList } from './pages/voyage-list/voyage-list';
import { VoyageDetail } from './pages/voyage-detail/voyage-detail';
import { VoyageSurprise } from './pages/voyage-suprise/voyage-surprise';
import { VoyageForm } from './pages/voyage-form/voyage-form';
import { MesVoyages } from './pages/mes-voyages/mes-voyages';

// Covoiturage
import { Covoiturage } from './pages/covoiturage/covoiturage';
import { TrajetList } from './pages/trajet-list/trajet-list';
import { TrajetDetail } from './pages/trajet-detail/trajet-detail';
import { TrajetForm } from './pages/trajet-form/trajet-form';
import { MesReservations } from './pages/reservations/reservations';

// Lieux & Decouverte
import { LieuList } from './pages/lieu-list/lieu-list';
import { LieuDetail } from './pages/lieu-detail/lieu-detail';
import { LieuForm } from './pages/lieu-form/lieu-form';
import { CategorieList } from './pages/categorie-list/categorie-list';
import { TagList } from './pages/tag-list/tag-list';
import { TransportOptimisation } from './pages/transport-optimisation/transport-optimisation';

// Location de voitures
import { VehiculeList } from './pages/vehicule-list/vehicule-list';
import { LocationList } from './pages/location-list/location-list';
import { NotificationList } from './pages/notification-list/notification-list';

import { authGuard } from './auth/auth.guard';
import { roleGuard } from './auth/role.guard';

const lieuxRoles = { roles: ['admin', 'user'] };

export const routes: Routes = [
  // Accueil public
  { path: '', component: Home },

  // Voyages (connexion Keycloak obligatoire : la Gateway exige un token)
  { path: 'voyages', component: VoyageList, canActivate: [authGuard] },
  { path: 'voyages/surprise', component: VoyageSurprise, canActivate: [authGuard] },
  { path: 'voyages/nouveau', component: VoyageForm, canActivate: [authGuard] },
  { path: 'mes-voyages', component: MesVoyages, canActivate: [authGuard] },
  { path: 'voyages/:id', component: VoyageDetail, canActivate: [authGuard] },

  // Covoiturage
  { path: 'covoiturage', component: Covoiturage, canActivate: [authGuard] },
  { path: 'covoiturage/trajets', component: TrajetList, canActivate: [authGuard] },
  { path: 'covoiturage/trajets/:id', component: TrajetDetail, canActivate: [authGuard] },
  { path: 'covoiturage/proposer', component: TrajetForm, canActivate: [authGuard] },
  { path: 'covoiturage/reservations', component: MesReservations, canActivate: [authGuard] },
  {
    path: 'reclamations',
    loadComponent: () => import('./pages/reclamations/reclamations')
      .then(({ ReclamationPage }) => ReclamationPage),
    canActivate: [authGuard],
  },

  // Lieux & Decouverte
  { path: 'lieux', component: LieuList, canActivate: [roleGuard], data: lieuxRoles },
  { path: 'lieux/ajouter', component: LieuForm, canActivate: [roleGuard], data: lieuxRoles },
  { path: 'lieux/categories', component: CategorieList, canActivate: [roleGuard], data: lieuxRoles },
  { path: 'lieux/tags', component: TagList, canActivate: [roleGuard], data: lieuxRoles },
  { path: 'lieux/:id/modifier', component: LieuForm, canActivate: [roleGuard], data: lieuxRoles },
  { path: 'lieux/:id/transport', component: TransportOptimisation, canActivate: [roleGuard], data: lieuxRoles },
  { path: 'lieux/:id', component: LieuDetail, canActivate: [roleGuard], data: lieuxRoles },

  // Location de voitures
  { path: 'location', component: VehiculeList, canActivate: [authGuard] },
  { path: 'location/reservations', component: LocationList, canActivate: [authGuard] },
  { path: 'notifications', component: NotificationList, canActivate: [authGuard] },

  // Marketplace de materiel
  {
    path: 'marketplace',
    loadComponent: () => import('./pages/marketplace/marketplace').then((m) => m.Marketplace),
    canActivate: [authGuard],
  },

  // Route inconnue
  { path: '**', redirectTo: '' },
];
