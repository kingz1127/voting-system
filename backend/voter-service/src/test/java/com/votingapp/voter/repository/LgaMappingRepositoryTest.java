package com.votingapp.voter.repository;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.voter.entity.LgaMapping;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class LgaMappingRepositoryTest {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16.3-alpine")
                    .withDatabaseName("voter")
                    .withUsername("voting")
                    .withPassword("voting");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", postgres::getJdbcUrl);
        r.add("spring.datasource.username", postgres::getUsername);
        r.add("spring.datasource.password", postgres::getPassword);
        r.add("spring.flyway.enabled", () -> "true");
        r.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @Autowired LgaMappingRepository repository;

    @Test
    void seedDataIsPresent() {
        assertTrue(repository.count() > 0);
    }

    @Test
    void ikejaMapsToLagosWest() {
        Optional<LgaMapping> mapping = repository
                .findByStateAndLga(NigerianState.LAGOS, "Ikeja");
        assertTrue(mapping.isPresent());
        assertEquals("Lagos West", mapping.get().getSenatorialDistrict());
        assertEquals("Ikeja", mapping.get().getFederalConstituency());
    }

    @Test
    void etiOsaMapsToLagosCentral() {
        Optional<LgaMapping> mapping = repository
                .findByStateAndLga(NigerianState.LAGOS, "Eti-Osa");
        assertTrue(mapping.isPresent());
        assertEquals("Lagos Central", mapping.get().getSenatorialDistrict());
    }

    @Test
    void unmappedLgaReturnsEmpty() {
        Optional<LgaMapping> mapping = repository
                .findByStateAndLga(NigerianState.ABIA, "Aba North");
        assertFalse(mapping.isPresent());
    }
}