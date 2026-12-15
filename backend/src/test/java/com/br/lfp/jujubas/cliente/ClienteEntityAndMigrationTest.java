package com.br.lfp.jujubas.cliente;

import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.cliente.dto.ClienteRequest;
import com.br.lfp.jujubas.cliente.entity.Cliente;
import jakarta.persistence.Column;
import jakarta.persistence.PrePersist;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.NotNull;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClienteEntityAndMigrationTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        if (validatorFactory != null) {
            validatorFactory.close();
        }
    }

    @Test
    void deveMapearColunaAtivoComValorPadraoEInativacaoLogica() throws Exception {
        Field ativoField = Cliente.class.getDeclaredField("ativo");
        assertEquals(Boolean.class, ativoField.getType());
        assertNotNull(ativoField.getAnnotation(NotNull.class));

        Column column = ativoField.getAnnotation(Column.class);
        assertNotNull(column);
        assertEquals("ativo", column.name());
        assertFalse(column.nullable());

        Cliente viaBuilder = Cliente.builder()
                .usuario(Usuario.builder().id(1L).build())
                .nome("Ana Paula")
                .telefone("11999990000")
                .build();
        assertEquals(Boolean.TRUE, viaBuilder.getAtivo());
        assertTrue(validator.validate(viaBuilder).isEmpty());

        viaBuilder.setAtivo(null);
        Method prePersist = Cliente.class.getDeclaredMethod("prePersist");
        assertNotNull(prePersist.getAnnotation(PrePersist.class));
        prePersist.setAccessible(true);
        prePersist.invoke(viaBuilder);
        assertEquals(Boolean.TRUE, viaBuilder.getAtivo());

        viaBuilder.inativar();
        assertEquals(Boolean.FALSE, viaBuilder.getAtivo());
    }

    @Test
    void deveValidarRegrasDoClienteRequest() {
        ClienteRequest validoComOpcionais = new ClienteRequest(
                "Maria Silva",
                "(11) 98888-7777",
                LocalDate.of(1990, 3, 20),
                "Alergia a amônia");
        assertTrue(validator.validate(validoComOpcionais).isEmpty());

        ClienteRequest validoSemOpcionais = new ClienteRequest(
                "Joana Lima",
                "11977776666",
                null,
                null);
        assertTrue(validator.validate(validoSemOpcionais).isEmpty());

        ClienteRequest nomeETelefoneEmBranco = new ClienteRequest("  ", "", LocalDate.now().plusDays(1), null);
        Set<ConstraintViolation<ClienteRequest>> violacoes = validator.validate(nomeETelefoneEmBranco);
        assertEquals(3, violacoes.size());

        ClienteRequest excedeTamanhos = new ClienteRequest("A".repeat(151), "9".repeat(21), null, null);
        Set<ConstraintViolation<ClienteRequest>> violacoesTamanho = validator.validate(excedeTamanhos);
        assertEquals(2, violacoesTamanho.size());
    }

    @Test
    void deveConterMigrationV2ComColunaAtivoEIndiceComposto() throws IOException {
        ClassPathResource resource = new ClassPathResource("db/migration/V2__adicionar_ativo_cliente.sql");
        assertTrue(resource.exists(), "Migration V2 deve existir no classpath");

        String sql = resource.getContentAsString(StandardCharsets.UTF_8);
        assertTrue(sql.contains("ALTER TABLE cliente"));
        assertTrue(sql.contains("ADD COLUMN ativo BOOLEAN NOT NULL DEFAULT TRUE"));
        assertTrue(sql.contains("idx_cliente_usuario_ativo"));
    }
}
