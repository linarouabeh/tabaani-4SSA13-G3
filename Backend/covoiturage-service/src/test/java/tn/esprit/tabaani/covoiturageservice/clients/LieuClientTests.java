package tn.esprit.tabaani.covoiturageservice.clients;

import com.sun.net.httpserver.HttpServer;
import feign.RequestInterceptor;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class LieuClientTests {
    private static HttpServer serveur;
    private static final AtomicReference<String> autorisation = new AtomicReference<>();
    @Autowired LieuClient client;
    @Autowired ApplicationContext contexte;

    @DynamicPropertySource
    static void lieux(DynamicPropertyRegistry registre) throws IOException {
        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveur.createContext("/api/lieux", appel -> {
            try (appel) {
                if (!"GET".equals(appel.getRequestMethod()) || !"/api/lieux".equals(appel.getRequestURI().toString())) {
                    appel.sendResponseHeaders(400, -1);
                    return;
                }
                autorisation.set(appel.getRequestHeaders().getFirst("Authorization"));
                byte[] json = """
                        [{"id":8,"nom":"Place","latitude":36.86,"longitude":10.19,
                          "categorie":{"id":2,"nom":"PLACE_PUBLIQUE"},"tags":[{"id":3,"nom":"Public"}]}]
                        """.getBytes(StandardCharsets.UTF_8);
                appel.getResponseHeaders().set("Content-Type", "application/json");
                appel.sendResponseHeaders(200, json.length);
                appel.getResponseBody().write(json);
            }
        });
        serveur.start();
        registre.add("spring.cloud.openfeign.client.config.lieux-decouverte-service.url",
                () -> "http://127.0.0.1:" + serveur.getAddress().getPort());
    }

    @AfterAll static void fermer() { serveur.stop(0); }
    @AfterEach void nettoyer() { RequestContextHolder.resetRequestAttributes(); }

    private void requete(String valeur) {
        var requete = new MockHttpServletRequest();
        requete.addHeader("Authorization", valeur);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(requete));
    }

    @Test
    void lireLieuxAvecJetonSeulementDansLeClientLieux() {
        assertTrue(contexte.getBeansOfType(RequestInterceptor.class).isEmpty());
        String jetonSimule = "Bearer test.entete.signature";
        requete(jetonSimule);
        var lieu = client.lister().get(0);
        assertEquals(jetonSimule, autorisation.get());
        assertEquals("PLACE_PUBLIQUE", lieu.categorie().nom());
        assertEquals(36.86, lieu.latitude());
        assertEquals("Public", lieu.tags().get(0).nom());
        nettoyer();
        client.lister();
        assertNull(autorisation.get());
    }

    @Test
    void ignorerLesAutresAutorisations() {
        for (String valeur : new String[]{"Basic exemple", "Bearer invalide"}) {
            requete(valeur);
            client.lister();
            assertNull(autorisation.get());
        }
    }
}
