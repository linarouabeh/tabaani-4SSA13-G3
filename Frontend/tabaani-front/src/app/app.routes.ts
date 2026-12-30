import { Routes } from '@angular/router';
import { Home } from './pages/home/home';
import { VoyageList } from './pages/voyage-list/voyage-list';
import { VoyageDetail } from './pages/voyage-detail/voyage-detail';
import { VoyageSurprise } from './pages/voyage-suprise/voyage-surprise';
import { VoyageForm } from './pages/voyage-form/voyage-form';
import { MesVoyages } from './pages/mes-voyages/mes-voyages';
import { LieuList } from './pages/lieu-list/lieu-list';

import { authGuard } from './auth/auth.guard';
import { roleGuard } from './auth/role.guard';

export const routes: Routes = [
  // Public
  { path: '', component: Home },

  // Voyages : connexion Keycloak obligatoire (la Gateway exige un token)
  { path: 'voyages', component: VoyageList, canActivate: [authGuard] },
  { path: 'voyages/surprise', component: VoyageSurprise, canActivate: [authGuard] },
  { path: 'voyages/nouveau', component: VoyageForm, canActivate: [authGuard] },
  { path: 'mes-voyages', component: MesVoyages, canActivate: [authGuard] },
  { path: 'voyages/:id', component: VoyageDetail, canActivate: [authGuard] },

  // Lieux (meme regle que la version de ta coequipiere)
  { path: 'lieux', component: LieuList, canActivate: [roleGuard], data: { roles: ['admin', 'user'] } },

  { path: '**', redirectTo: '' }
];