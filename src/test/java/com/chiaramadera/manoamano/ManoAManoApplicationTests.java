package com.chiaramadera.manoamano;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class ManoAManoApplicationTests {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void flywayAplicaLaMigracionInicial() {
        // La tabla ya no arranca vacía: el arranque crea el administrador inicial (S5)
        Integer migraciones = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '1' AND success", Integer.class);
        assertThat(migraciones).isEqualTo(1);
        Integer tablas = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_name = 'usuario'", Integer.class);
        assertThat(tablas).isEqualTo(1);
    }
}
