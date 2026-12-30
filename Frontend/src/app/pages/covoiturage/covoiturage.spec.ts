import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { Covoiturage } from './covoiturage';
import { CovoiturageService } from '../../services/covoiturage.service';

describe('Covoiturage', () => {
  let component: Covoiturage;
  let fixture: ComponentFixture<Covoiturage>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Covoiturage],
      providers: [
        provideRouter([]),
        { provide: CovoiturageService, useValue: { listerTrajets: () => of([]) } },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Covoiturage);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
