package com.chiaramadera.manoamano.dto;

import com.chiaramadera.manoamano.model.Rol;

/** Datos públicos de un usuario: nunca incluye el hash de la contraseña. */
public record UsuarioResponse(Long id, String nombre, String email, Rol rol) {
}
