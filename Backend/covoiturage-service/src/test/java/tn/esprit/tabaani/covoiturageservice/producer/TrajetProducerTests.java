package tn.esprit.tabaani.covoiturageservice.producer;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.*;

class TrajetProducerTests {

    private final RabbitTemplate template = mock(RabbitTemplate.class);
    private final TrajetProducer producer = new TrajetProducer(template);
    private static final String MESSAGE = "Nouveau trajet disponible : Tunis vers Tabarka";

    @Test
    void publieUneChaineDansTrajetQueue() {
        producer.publier("Tunis", "Tabarka");

        verify(template).convertAndSend("trajetQueue", MESSAGE);
        verifyNoMoreInteractions(template);
    }

    @Test
    void erreurAmqpNeFaitPasEchouerLaCreationDejaValidee() {
        doThrow(new AmqpException("Erreur simulée")).when(template).convertAndSend("trajetQueue", MESSAGE);

        assertDoesNotThrow(() -> producer.publier("Tunis", "Tabarka"));
        verify(template).convertAndSend("trajetQueue", MESSAGE);
    }
}
