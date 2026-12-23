package com.br.lfp.jujubas.catalogo;

import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.catalogo.dto.ServicoRequest;
import com.br.lfp.jujubas.catalogo.entity.Servico;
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
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServicoEntityAndMigrationTest {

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
        Field ativoField = Servico.class.getDeclaredField("ativo");
        assertEquals(Boolean.class, ativoField.getType());
        assertNotNull(ativoField.getAnnotation(NotNull.class));

        Column column = ativoField.getAnnotation(Column.class);
        assertNotNull(column);
        assertEquals("ativo", column.name());
        assertFalse(column.nullable());

        Servico viaBuilder = Servico.builder()
                .usuario(Usuario.builder().id(1L).build())
                .categoria("Corte")
                .nomeVariacao("Simples")
                .precoPadrao(new BigDecimal("80.00"))
                .build();
        assertEquals(Boolean.TRUE, viaBuilder.getAtivo());
        assertTrue(validator.validate(viaBuilder).isEmpty());

        viaBuilder.setAtivo(null);
        Method prePersist = Servico.class.getDeclaredMethod("prePersist");
        assertNotNull(prePersist.getAnnotation(PrePersist.class));
        prePersist.setAccessible(true);
        prePersist.invoke(viaBuilder);
        assertEquals(Boolean.TRUE, viaBuilder.getAtivo());

        viaBuilder.inativar();
        assertEquals(Boolean.FALSE, viaBuilder.getAtivo());
    }

    @Test
    void deveValidarRegrasDoServicoRequest() {
        ServicoRequest validoComRecorrencia = new ServicoRequest(
                "Coloração",
                "Retoque de Raiz",
                new BigDecimal("180.00"),
                45);
        assertTrue(validator.validate(validoComRecorrencia).isEmpty());

        ServicoRequest validoSemRecorrenciaComPrecoZero = new ServicoRequest(
                "Avaliação",
                "Teste de Mecha",
                BigDecimal.ZERO,
                null);
        assertTrue(validator.validate(validoSemRecorrenciaComPrecoZero).isEmpty());

        ServicoRequest camposObrigatoriosInvalidos = new ServicoRequest(
                "   ",
                "",
                new BigDecimal("-10.00"),
                0);
        Set<ConstraintViolation<ServicoRequest>> violacoesObrigatorios = validator.validate(camposObrigatoriosInvalidos);
        assertEquals(4, violacoesObrigatorios.size());

        ServicoRequest precoNuloERecorrenciaNegativa = new ServicoRequest(
                "Mechas",
                "Cabelo Todo",
                null,
                -5);
        Set<ConstraintViolation<ServicoRequest>> violacoesNulo = validator.validate(precoNuloERecorrenciaNegativa);
        assertEquals(2, violacoesNulo.size());

        ServicoRequest excedeTamanhosEDigitos = new ServicoRequest(
                "C".repeat(151),
                "N".repeat(151),
                new BigDecimal("123456789.123"),
                120);
        Set<ConstraintViolation<ServicoRequest>> violacoesLimites = validator.validate(excedeTamanhosEDigitos);
        assertEquals(3, violacoesLimites.size());
    }

    @Test
    void deveConterMigrationV3ComColunaAtivoEIndiceComposto() throws IOException {
        ClassPathResource resource = new ClassPathResource("db/migration/V3__adicionar_ativo_servico.sql");
        assertTrue(resource.exists(), "Migration V3 deve existir no classpath");

        String sql = resource.getContentAsString(StandardCharsets.UTF_8);
        assertTrue(sql.contains("ALTER TABLE servico"));
        assertTrue(sql.contains("ADD COLUMN ativo BOOLEAN NOT NULL DEFAULT TRUE"));
        assertTrue(sql.contains("idx_servico_usuario_ativo"));
    }
}
