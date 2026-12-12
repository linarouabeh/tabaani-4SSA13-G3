import { Routes } from '@angular/router';
import { Home } from './pages/home/home';
import { VoyageList } from './pages/voyage-list/voyage-list';
import { VoyageDetail } from './pages/voyage-detail/voyage-detail';

export const routes: Routes = [
  { path: '', component: Home },
  { path: 'voyages', component: VoyageList },
  { path: 'voyages/:id', component: VoyageDetail },
  { path: '**', redirectTo: '' }
];
