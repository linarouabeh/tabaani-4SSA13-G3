import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule, NgForm } from '@angular/forms';
import { AuthService } from '../../auth/auth.service';
import { Reclamation, ReclamationDraft } from '../../models/reclamation';
import { ReclamationService } from '../../services/reclamation.service';
import { PassagerProfilService } from '../../services/passager-profil.service';

const emptyDraft = (): ReclamationDraft => ({
  titre: '',
  description: '',
  utilisateurId: null,
  referenceType: '',
  referenceId: null
});

@Component({
  selector: 'app-reclamations',
  imports: [DatePipe, FormsModule],
  templateUrl: './reclamations.html',
  styleUrl: './reclamations.css'
})
export class ReclamationPage implements OnInit {
  private readonly service = inject(ReclamationService);
  readonly auth = inject(AuthService);
  readonly profils = inject(PassagerProfilService).liste();
  selectedUserId: number | null = this.profils[0]?.utilisateurId ?? null;

  reclamations = signal<Reclamation[]>([]);
  chargement = signal(true);
  saving = signal(false);
  erreur = signal<string | null>(null);
  message = signal<string | null>(null);
  editingId = signal<number | null>(null);
  draft = emptyDraft();

  ngOnInit(): void {
    this.loadReclamations();
  }

  loadReclamations(): void {
    if (this.selectedUserId === null) {
      this.reclamations.set([]);
      return;
    }
    this.chargement.set(true);
    this.erreur.set(null);
    this.service.getByUser(this.selectedUserId).subscribe({
      next: data => {
        this.reclamations.set(data);
        this.chargement.set(false);
      },
      error: error => {
        this.erreur.set(this.errorMessage(error, 'Impossible de charger les réclamations.'));
        this.chargement.set(false);
      }
    });
  }

  saveReclamation(form: NgForm): void {
    if (form.invalid || this.selectedUserId === null) {
      return;
    }

    const id = this.editingId();
    const payload: ReclamationDraft = {
      ...this.draft,
      utilisateurId: this.selectedUserId,
      referenceType: this.draft.referenceType?.trim() || null,
      referenceId: this.draft.referenceType?.trim() ? this.draft.referenceId : null,
    };

    this.erreur.set(null);
    this.message.set(null);
    this.saving.set(true);
    const request = id === null
      ? this.service.create(payload)
      : this.service.update(id, payload);

    request.subscribe({
      next: saved => {
        this.saving.set(false);
        this.reclamations.update(items => id === null
          ? [saved, ...items]
          : items.map(item => item.id === id ? saved : item));
        this.message.set(id === null
          ? 'Réclamation créée avec succès.'
          : 'Réclamation modifiée avec succès.');
        this.resetForm(form);
      },
      error: error => {
        this.saving.set(false);
        this.erreur.set(this.errorMessage(error, 'Impossible d’enregistrer la réclamation.'));
      }
    });
  }

  editReclamation(reclamation: Reclamation): void {
    this.editingId.set(reclamation.id);
    this.draft = {
      titre: reclamation.titre,
      description: reclamation.description,
      utilisateurId: reclamation.utilisateurId,
      referenceType: reclamation.referenceType ?? '',
      referenceId: reclamation.referenceId
    };
    this.message.set(null);
    this.erreur.set(null);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  deleteReclamation(reclamation: Reclamation): void {
    if (!window.confirm(`Supprimer la réclamation « ${reclamation.titre} » ?`)) {
      return;
    }

    this.erreur.set(null);
    this.message.set(null);
    this.service.delete(reclamation.id).subscribe({
      next: () => {
        this.reclamations.update(items => items.filter(item => item.id !== reclamation.id));
        this.message.set('Réclamation supprimée.');
        if (this.editingId() === reclamation.id) {
          this.resetForm();
        }
      },
      error: error => {
        this.erreur.set(this.errorMessage(error, 'Impossible de supprimer la réclamation.'));
      }
    });
  }

  resetForm(form?: NgForm): void {
    this.editingId.set(null);
    this.draft = emptyDraft();
    form?.resetForm({ ...this.draft, profil: this.selectedUserId });
  }

  onProfileChange(): void {
    this.resetForm();
    this.loadReclamations();
  }

  statusLabel(reclamation: Reclamation): string {
    return reclamation.statutId === null ? 'Statut à attribuer' : 'Statut attribué';
  }

  private errorMessage(error: unknown, fallback: string): string {
    if (error instanceof HttpErrorResponse) {
      if (error.status === 0) {
        return 'API inaccessible. Vérifie que le Gateway et le proxy Angular sont démarrés.';
      }
      if (error.status === 200) {
        return `${fallback} Le serveur a répondu HTTP 200 avec un contenu inattendu; vérifie le proxy Angular et la réponse JSON de l’API.`;
      }
      return `${fallback} (HTTP ${error.status})`;
    }
    return fallback;
  }
}
