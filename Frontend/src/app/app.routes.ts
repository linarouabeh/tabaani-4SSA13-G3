import { Routes } from '@angular/router';
import { Home } from './pages/home/home';
import { VoyageList } from './pages/voyage-list/voyage-list';
import { VoyageDetail } from './pages/voyage-detail/voyage-detail';
import { Covoiturage } from './pages/covoiturage/covoiturage';
import { TrajetList } from './pages/trajet-list/trajet-list';
import { TrajetDetail } from './pages/trajet-detail/trajet-detail';
import { TrajetForm } from './pages/trajet-form/trajet-form';
import { MesReservations } from './pages/reservations/reservations';
import { ReclamationPage } from './pages/reclamations/reclamations';

export const routes: Routes = [
  { path: '', component: Home },
  { path: 'voyages', component: VoyageList },
  { path: 'voyages/:id', component: VoyageDetail },
  { path: 'covoiturage', component: Covoiturage },
  { path: 'covoiturage/trajets', component: TrajetList },
  { path: 'covoiturage/trajets/:id', component: TrajetDetail },
  { path: 'covoiturage/proposer', component: TrajetForm },
  { path: 'covoiturage/reservations', component: MesReservations },
  { path: 'reclamations', component: ReclamationPage },
  { path: '**', redirectTo: '' }
];
