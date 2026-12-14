package com.chiaramadera.manoamano.security;

import java.time.Instant;

/** Token firmado y el instante en que expira (igual al claim {@code exp}). */
public record TokenEmitido(String token, Instant expiraEn) {
}
