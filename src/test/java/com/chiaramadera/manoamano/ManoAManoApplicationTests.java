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
        Integer usuarios = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM usuario", Integer.class);
        assertThat(usuarios).isZero();
    }
}
