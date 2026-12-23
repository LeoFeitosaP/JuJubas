package com.br.lfp.jujubas.auth;

import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.repository.UsuarioRepository;
import com.br.lfp.jujubas.auth.security.SeedUserProperties;
import com.br.lfp.jujubas.auth.service.InitialUserProvisioner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InitialUserProvisionerTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Test
    void deveProvisionarDeFormaIdempotenteQuandoConfigurado() {
        SeedUserProperties properties = new SeedUserProperties(
                "Juju Inicial", "  JUJU@Salao.COM ", "SenhaInicial123");
        InitialUserProvisioner provisioner = new InitialUserProvisioner(
                properties, usuarioRepository, passwordEncoder);

        when(usuarioRepository.existsByEmail("juju@salao.com"))
                .thenReturn(false)
                .thenReturn(true);

        DefaultApplicationArguments args = new DefaultApplicationArguments();
        provisioner.run(args);
        provisioner.run(args);

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository, times(1)).save(captor.capture());

        Usuario saved = captor.getValue();
        assertEquals("Juju Inicial", saved.getNome());
        assertEquals("juju@salao.com", saved.getEmail());
        assertTrue(passwordEncoder.matches("SenhaInicial123", saved.getSenhaHash()));
    }

    @Test
    void naoDeveCriarUsuarioQuandoVariaveisDeAmbienteEstiveremAusentes() {
        SeedUserProperties emptyProperties = new SeedUserProperties("", "", "");
        InitialUserProvisioner provisioner = new InitialUserProvisioner(
                emptyProperties, usuarioRepository, passwordEncoder);

        provisioner.run(new DefaultApplicationArguments());

        verify(usuarioRepository, never()).existsByEmail(any());
        verify(usuarioRepository, never()).save(any());
    }
}
