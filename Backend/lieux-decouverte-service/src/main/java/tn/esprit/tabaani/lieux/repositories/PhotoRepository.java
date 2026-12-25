
package tn.esprit.tabaani.lieux.repositories;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import tn.esprit.tabaani.lieux.entities.Photo;

import java.util.Optional;
import java.util.List;

public interface PhotoRepository
        extends JpaRepository<Photo, Long> {

    List<Photo> findByLieu_IdOrderByIdAsc(Long lieuId);

    Optional<Photo> findByIdAndLieu_Id(
            Long id,
            Long lieuId
    );

    // Vérifier si le lieu possède des photos
    boolean existsByLieu_Id(Long lieuId);

    // F5 - Verrouillage pessimiste de la photo
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Photo p WHERE p.id = :photoId")
    Optional<Photo> findByIdForUpdate(
            @Param("photoId") Long photoId
    );
}
