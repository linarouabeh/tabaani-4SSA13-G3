package com.exemple.reclamation.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.exemple.reclamation.entity.Reclamation;
import com.exemple.reclamation.event.ReclamationEventPublisher;
import com.exemple.reclamation.repository.ReclamationRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReclamationServiceTest {

    @Mock
    private ReclamationRepository repository;

    @Mock
    private ReclamationEventPublisher eventPublisher;

    @InjectMocks
    private ReclamationService service;

    @Test
    void createNormalizesContentAndPublishesCreatedEvent() {
        Reclamation request = reclamation(
                99L, "  Voyage retardé  ", "  Le départ est en retard  ", 4L);
        request.setDateCreation(java.time.LocalDateTime.parse("2026-01-01T10:00:00"));
        when(repository.save(request)).thenReturn(request);

        Reclamation created = service.create(request);

        assertEquals("Voyage retardé", created.getTitre());
        assertEquals("Le départ est en retard", created.getDescription());
        assertEquals("VOYAGE", created.getReferenceType());
        org.junit.jupiter.api.Assertions.assertNull(created.getId());
        org.junit.jupiter.api.Assertions.assertNull(created.getDateCreation());
        verify(eventPublisher).reclamationCreated(created);
    }

    @Test
    void createRejectsIncompleteReference() {
        Reclamation request = reclamation(null, "Titre", "Description", null);
        request.setReferenceType("VOYAGE");

        assertThrows(IllegalArgumentException.class, () -> service.create(request));

        verify(repository, never()).save(request);
        verify(eventPublisher, never()).reclamationCreated(request);
    }

    @Test
    void updatePreservesOwnershipAndReferenceAndPublishesStatusChange() {
        Reclamation existing = reclamation(8L, "Ancien", "Ancienne description", 2L);
        existing.setUtilisateurId(12L);
        existing.setCategorieId(3L);
        existing.setStatutId(1L);
        Reclamation changes = reclamation(null, " Nouveau ", " Nouvelle description ", null);
        changes.setStatutId(2L);
        when(repository.findById(8L)).thenReturn(Optional.of(existing));
        when(repository.save(existing)).thenReturn(existing);

        Reclamation updated = service.update(8L, changes).orElseThrow();

        assertEquals("Nouveau", updated.getTitre());
        assertEquals("Nouvelle description", updated.getDescription());
        assertEquals(12L, updated.getUtilisateurId());
        assertEquals(3L, updated.getCategorieId());
        assertEquals("voyage", updated.getReferenceType());
        assertEquals(2L, updated.getReferenceId());
        assertEquals(2L, updated.getStatutId());
        verify(eventPublisher).reclamationStatusChanged(updated);
    }

    @Test
    void updateWithoutStatusChangeDoesNotPublishStatusEvent() {
        Reclamation existing = reclamation(8L, "Ancien", "Ancienne description", 2L);
        existing.setStatutId(1L);
        Reclamation changes = reclamation(null, "Nouveau", "Description", null);
        when(repository.findById(8L)).thenReturn(Optional.of(existing));
        when(repository.save(existing)).thenReturn(existing);

        service.update(8L, changes).orElseThrow();

        verify(eventPublisher, never()).reclamationStatusChanged(existing);
    }

    @Test
    void deletePublishesDeletedEventOnlyForExistingReclamation() {
        Reclamation existing = reclamation(8L, "Titre", "Description", 2L);
        when(repository.findById(8L)).thenReturn(Optional.of(existing));

        service.delete(8L);

        verify(repository).deleteById(8L);
        verify(eventPublisher).reclamationDeleted(existing);
    }

    private Reclamation reclamation(
            Long id, String titre, String description, Long referenceId) {
        Reclamation reclamation = new Reclamation();
        reclamation.setId(id);
        reclamation.setTitre(titre);
        reclamation.setDescription(description);
        reclamation.setReferenceType(referenceId == null ? null : "voyage");
        reclamation.setReferenceId(referenceId);
        return reclamation;
    }
}
