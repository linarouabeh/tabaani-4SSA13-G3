package tn.esprit.awd.payment.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.awd.payment.entity.Payment;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByReservationId(Long reservationId);
}
