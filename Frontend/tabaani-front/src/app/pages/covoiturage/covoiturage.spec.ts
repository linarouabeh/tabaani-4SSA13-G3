import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Covoiturage } from './covoiturage';

describe('Covoiturage', () => {
  let component: Covoiturage;
  let fixture: ComponentFixture<Covoiturage>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Covoiturage],
      providers: [provideRouter([])],
    }).compileComponents();

    fixture = TestBed.createComponent(Covoiturage);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
