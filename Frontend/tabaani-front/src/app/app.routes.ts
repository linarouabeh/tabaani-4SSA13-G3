import { Routes } from '@angular/router';

import { Home } from './pages/home/home';
import { VoyageList } from './pages/voyage-list/voyage-list';
import { VoyageDetail } from './pages/voyage-detail/voyage-detail';
import { Covoiturage } from './pages/covoiturage/covoiturage';
import { TrajetList } from './pages/trajet-list/trajet-list';
import { TrajetDetail } from './pages/trajet-detail/trajet-detail';
import { TrajetForm } from './pages/trajet-form/trajet-form';
import { MesReservations } from './pages/reservations/reservations';
import { LieuList } from './pages/lieu-list/lieu-list';
import { LieuDetail } from './pages/lieu-detail/lieu-detail';
import { LieuForm } from './pages/lieu-form/lieu-form';
import { CategorieList } from './pages/categorie-list/categorie-list';
import { TagList } from './pages/tag-list/tag-list';
import { TransportOptimisation } from './pages/transport-optimisation/transport-optimisation';

import { authGuard } from './auth/auth.guard';
import { roleGuard } from './auth/role.guard';

export const routes: Routes = [
  // Accueil public
  {
    path: '',
    component: Home,
  },

  // Voyages
  {
    path: 'voyages',
    component: VoyageList,
    canActivate: [authGuard],
  },
  {
    path: 'voyages/:id',
    component: VoyageDetail,
    canActivate: [authGuard],
  },

  // Covoiturage
  {
    path: 'covoiturage',
    component: Covoiturage,
    canActivate: [authGuard],
  },
  {
    path: 'covoiturage/trajets',
    component: TrajetList,
    canActivate: [authGuard],
  },
  {
    path: 'covoiturage/trajets/:id',
    component: TrajetDetail,
    canActivate: [authGuard],
  },
  {
    path: 'covoiturage/proposer',
    component: TrajetForm,
    canActivate: [authGuard],
  },
  {
    path: 'covoiturage/reservations',
    component: MesReservations,
    canActivate: [authGuard],
  },

  // Lieux & Découverte
  {
    path: 'lieux',
    component: LieuList,
    canActivate: [roleGuard],
    data: { roles: ['admin', 'user'] },
  },
  {
    path: 'lieux/ajouter',
    component: LieuForm,
    canActivate: [roleGuard],
    data: { roles: ['admin', 'user'] },
  },
  {
    path: 'lieux/categories',
    component: CategorieList,
    canActivate: [roleGuard],
    data: { roles: ['admin', 'user'] },
  },
  {
    path: 'lieux/tags',
    component: TagList,
    canActivate: [roleGuard],
    data: { roles: ['admin', 'user'] },
  },
  {
    path: 'lieux/:id/modifier',
    component: LieuForm,
    canActivate: [roleGuard],
    data: { roles: ['admin', 'user'] },
  },
  {
    path: 'lieux/:id/transport',
    component: TransportOptimisation,
    canActivate: [roleGuard],
    data: { roles: ['admin', 'user'] },
  },
  {
    path: 'lieux/:id',
    component: LieuDetail,
    canActivate: [roleGuard],
    data: { roles: ['admin', 'user'] },
  },

  // Route inconnue
  {
    path: '**',
    redirectTo: '',
  },
];
