import { Routes } from '@angular/router';
import { Home } from './pages/home/home';
import { VoyageList } from './pages/voyage-list/voyage-list';
import { VoyageDetail } from './pages/voyage-detail/voyage-detail';
import { LieuList } from './pages/lieu-list/lieu-list';
import { MesVoyages } from './pages/mes-voyages/mes-voyages';
import { VoyageSurprise } from './pages/voyage-suprise/voyage-surprise';
import { VoyageForm } from './pages/voyage-form/voyage-form';

export const routes: Routes = [
  { path: '', component: Home },
  { path: 'voyages', component: VoyageList },
  { path: 'voyages/surprise', component: VoyageSurprise },
  { path: 'mes-voyages', component: MesVoyages },
    { path: 'voyages/nouveau', component: VoyageForm },
  { path: 'voyages/:id', component: VoyageDetail },
  { path: 'lieux', component: LieuList },
  { path: '**', redirectTo: '' }
];