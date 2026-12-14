package com.chiaramadera.manoamano.mapper;

import com.chiaramadera.manoamano.dto.UsuarioResponse;
import com.chiaramadera.manoamano.model.Usuario;
import org.springframework.stereotype.Component;

@Component
public class UsuarioMapper {

    public UsuarioResponse aRespuesta(Usuario usuario) {
        return new UsuarioResponse(usuario.getId(), usuario.getNombre(), usuario.getEmail(), usuario.getRol());
    }
}
