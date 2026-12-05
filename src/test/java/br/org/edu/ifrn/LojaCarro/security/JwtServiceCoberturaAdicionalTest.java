package br.org.edu.ifrn.LojaCarro.security;

import br.org.edu.ifrn.LojaCarro.model.Usuario;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtServiceCoberturaAdicionalTest {
    @Mock JwtEncoder encoder;
    private Usuario usuario(String perfil,Boolean ativo,Long id) {
        Usuario u=new Usuario();u.setId(id);u.setCargo(perfil);u.setAtivo(ativo);u.setNome("Teste");return u;
    }
    @Test void geraTokenValidoParaCliente() {
        when(encoder.encode(any(JwtEncoderParameters.class)))
                .thenReturn(Jwt.withTokenValue("jwt-teste").header("alg","HS256").claim("x","y").build());
        assertEquals("jwt-teste",new JwtService(encoder).gerarToken(usuario("CLIENTE",true,3L)));
        verify(encoder).encode(any(JwtEncoderParameters.class));
    }
    @Test void geraTokenValidoParaAdmin() {
        when(encoder.encode(any(JwtEncoderParameters.class)))
                .thenReturn(Jwt.withTokenValue("jwt-admin").header("alg","HS256").claim("x","y").build());
        assertEquals("jwt-admin",new JwtService(encoder).gerarToken(usuario("ADMIN",true,4L)));
    }
    @Test void recusaPerfilNaoPermitido() {
        assertThrows(IllegalArgumentException.class,
                ()->new JwtService(encoder).gerarToken(usuario("VENDEDOR",true,4L)));
    }
    @Test void recusaUsuarioInativoESemId() {
        var service=new JwtService(encoder);
        assertThrows(IllegalArgumentException.class,()->service.gerarToken(usuario("CLIENTE",false,4L)));
        assertThrows(IllegalArgumentException.class,()->service.gerarToken(usuario("CLIENTE",true,null)));
        verifyNoInteractions(encoder);
    }
}
