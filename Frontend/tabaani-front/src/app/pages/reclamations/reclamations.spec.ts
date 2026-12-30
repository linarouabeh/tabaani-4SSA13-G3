import { ComponentFixture, TestBed } from '@angular/core/testing';
import { NgForm } from '@angular/forms';
import { of } from 'rxjs';
import { AuthService } from '../../auth/auth.service';
import { Reclamation } from '../../models/reclamation';
import { ReclamationService } from '../../services/reclamation.service';
import { ReclamationPage } from './reclamations';

describe('ReclamationPage', () => {
  let component: ReclamationPage;
  let fixture: ComponentFixture<ReclamationPage>;
  let service: {
    getAll: ReturnType<typeof vi.fn>;
    getByUser: ReturnType<typeof vi.fn>;
    create: ReturnType<typeof vi.fn>;
    update: ReturnType<typeof vi.fn>;
    delete: ReturnType<typeof vi.fn>;
  };

  beforeEach(async () => {
    service = {
      getAll: vi.fn().mockReturnValue(of([])),
      getByUser: vi.fn().mockReturnValue(of([])),
      create: vi.fn(),
      update: vi.fn(),
      delete: vi.fn().mockReturnValue(of(undefined)),
    };

    await TestBed.configureTestingModule({
      imports: [ReclamationPage],
      providers: [
        { provide: ReclamationService, useValue: service },
        { provide: AuthService, useValue: { isAdmin: () => true } },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(ReclamationPage);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  afterEach(() => vi.restoreAllMocks());

  it('creates, updates, and deletes a reclamation through the service', () => {
    const created: Reclamation = {
      id: 1,
      titre: 'Paiement débité',
      description: 'Je ne reconnais pas le débit.',
      dateCreation: null,
      categorieId: null,
      statutId: null,
      utilisateurId: 42,
      referenceType: null,
      referenceId: null,
    };
    const updated = { ...created, titre: 'Débit à vérifier' };
    service.create.mockReturnValue(of(created));
    service.update.mockReturnValue(of(updated));
    const form = { invalid: false, resetForm: vi.fn() } as unknown as NgForm;

    component.draft = {
      titre: created.titre,
      description: created.description,
      utilisateurId: 42,
      referenceType: '',
      referenceId: 12,
    };
    component.saveReclamation(form);

    expect(service.create).toHaveBeenCalledWith(expect.objectContaining({
      utilisateurId: 42,
      referenceType: null,
      referenceId: null,
    }));
    expect(component.reclamations()).toEqual([created]);
    expect(service.getByUser).toHaveBeenCalledWith(42);

    vi.spyOn(window, 'scrollTo').mockImplementation(() => undefined);
    component.editReclamation(created);
    component.draft.titre = updated.titre;
    component.saveReclamation(form);

    expect(service.update).toHaveBeenCalledWith(1, expect.objectContaining({
      titre: updated.titre,
    }));
    expect(component.reclamations()).toEqual([updated]);

    vi.spyOn(window, 'confirm').mockReturnValue(true);
    component.deleteReclamation(updated);

    expect(service.delete).toHaveBeenCalledWith(1);
    expect(component.reclamations()).toEqual([]);
  });
});
