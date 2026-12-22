package tn.esprit.tabaani.lieux.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.tabaani.lieux.entities.Photo;
import java.util.Optional;
import java.util.List;

public interface PhotoRepository extends JpaRepository<Photo, Long> {

    List<Photo> findByLieu_IdOrderByIdAsc(Long lieuId);
    Optional<Photo> findByIdAndLieu_Id(Long id, Long lieuId);
}