package tn.esprit.tabaani.lieux.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.request
        .SecurityMockMvcRequestPostProcessors.jwt;

import static org.springframework.security.test.web.servlet.setup
        .SecurityMockMvcConfigurers.springSecurity;

import static org.springframework.test.web.servlet.request
        .MockMvcRequestBuilders.*;

import static org.springframework.test.web.servlet.result
        .MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "a1.rabbitmq.enabled=false",
        "a1.rabbitmq.listener.auto-startup=false"
})
@ActiveProfiles("test")
class SecurityConfigTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void healthSansTokenRetourne200() throws Exception {

        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }

    @Test
    void getLieuxSansTokenRetourne401() throws Exception {

        mockMvc.perform(get("/api/lieux"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getLieuxAvecUserRetourne200() throws Exception {

        mockMvc.perform(get("/api/lieux")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER")
                        )))
                .andExpect(status().isOk());
    }

    @Test
    void getLieuxAvecAdminRetourne200() throws Exception {

        mockMvc.perform(get("/api/lieux")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_ADMIN")
                        )))
                .andExpect(status().isOk());
    }

    @Test
    void getLieuxSansRoleRetourne403() throws Exception {

        mockMvc.perform(get("/api/lieux")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("SCOPE_profile")
                        )))
                .andExpect(status().isForbidden());
    }

    @Test
    void deleteLieuSansTokenRetourne401() throws Exception {

        mockMvc.perform(delete("/api/lieux/999999"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deleteLieuAvecUserRetourne403() throws Exception {

        mockMvc.perform(delete("/api/lieux/999999")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER")
                        )))
                .andExpect(status().isForbidden());
    }

    @Test
    void actuatorInfoAvecUserRetourne403() throws Exception {

        mockMvc.perform(get("/actuator/info")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER")
                        )))
                .andExpect(status().isForbidden());
    }

    @Test
    void actuatorInfoAvecAdminRetourne200() throws Exception {

        mockMvc.perform(get("/actuator/info")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_ADMIN")
                        )))
                .andExpect(status().isOk());
    }
}