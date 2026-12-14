package com.chiaramadera.manoamano.security;

import com.chiaramadera.manoamano.model.Rol;

/** Principal de una request autenticada con JWT: el id ({@code sub}) y el rol del token. */
public record UsuarioAutenticado(Long id, Rol rol) {
}
