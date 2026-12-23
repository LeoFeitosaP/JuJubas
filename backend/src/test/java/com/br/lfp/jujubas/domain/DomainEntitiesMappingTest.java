package com.br.lfp.jujubas.domain;

import com.br.lfp.jujubas.agenda.entity.Atendimento;
import com.br.lfp.jujubas.agenda.entity.ItemAtendimento;
import com.br.lfp.jujubas.agenda.entity.StatusAtendimento;
import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.catalogo.entity.Servico;
import com.br.lfp.jujubas.cliente.entity.Cliente;
import com.br.lfp.jujubas.financeiro.entity.Despesa;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DomainEntitiesMappingTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    private static final List<Class<?>> ALL_ENTITIES = List.of(
            Usuario.class,
            Cliente.class,
            Servico.class,
            Atendimento.class,
            ItemAtendimento.class,
            Despesa.class);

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
    void deveMapearTodasAsEntidadesETabelasExatas() {
        Map<Class<?>, String> expectedTables = Map.of(
                Usuario.class, "usuario",
                Cliente.class, "cliente",
                Servico.class, "servico",
                Atendimento.class, "atendimento",
                ItemAtendimento.class, "item_atendimento",
                Despesa.class, "despesa");

        expectedTables.forEach((entityClass, tableName) -> {
            assertNotNull(entityClass.getAnnotation(Entity.class), entityClass.getSimpleName() + " deve ter @Entity");
            Table table = entityClass.getAnnotation(Table.class);
            assertNotNull(table, entityClass.getSimpleName() + " deve ter @Table");
            assertEquals(tableName, table.name());
        });
    }

    @Test
    void deveMapearChavePrimariaIdentityLongEmTodasAsEntidades() throws NoSuchFieldException {
        for (Class<?> entityClass : ALL_ENTITIES) {
            Field idField = entityClass.getDeclaredField("id");
            assertEquals(Long.class, idField.getType());
            assertNotNull(idField.getAnnotation(Id.class), entityClass.getSimpleName() + ".id deve ter @Id");
            GeneratedValue generatedValue = idField.getAnnotation(GeneratedValue.class);
            assertNotNull(generatedValue, entityClass.getSimpleName() + ".id deve ter @GeneratedValue");
            assertEquals(GenerationType.IDENTITY, generatedValue.strategy());
        }
    }

    @Test
    void deveConfigurarTodosOsManyToOneComFetchLazyEObrigatorio() throws NoSuchFieldException {
        Map<Field, String> expectedJoinColumns = Map.of(
                Cliente.class.getDeclaredField("usuario"), "usuario_id",
                Servico.class.getDeclaredField("usuario"), "usuario_id",
                Atendimento.class.getDeclaredField("usuario"), "usuario_id",
                Atendimento.class.getDeclaredField("cliente"), "cliente_id",
                ItemAtendimento.class.getDeclaredField("atendimento"), "atendimento_id",
                ItemAtendimento.class.getDeclaredField("servico"), "servico_id",
                Despesa.class.getDeclaredField("usuario"), "usuario_id");

        int manyToOneCount = 0;
        for (Class<?> entityClass : ALL_ENTITIES) {
            for (Field field : entityClass.getDeclaredFields()) {
                ManyToOne manyToOne = field.getAnnotation(ManyToOne.class);
                if (manyToOne != null) {
                    manyToOneCount++;
                    assertEquals(FetchType.LAZY, manyToOne.fetch(),
                            entityClass.getSimpleName() + "." + field.getName() + " deve usar FetchType.LAZY");
                    assertFalse(manyToOne.optional(),
                            entityClass.getSimpleName() + "." + field.getName() + " deve ter optional = false");

                    JoinColumn joinColumn = field.getAnnotation(JoinColumn.class);
                    assertNotNull(joinColumn,
                            entityClass.getSimpleName() + "." + field.getName() + " deve ter @JoinColumn");
                    assertFalse(joinColumn.nullable(),
                            entityClass.getSimpleName() + "." + field.getName() + " deve ter nullable = false");
                    assertEquals(expectedJoinColumns.get(field), joinColumn.name());
                }
            }
        }

        assertEquals(7, manyToOneCount);
    }

    @Test
    void deveUsarBigDecimalComPrecisao10Escala2EmTodosOsCamposMonetarios() throws NoSuchFieldException {
        List<Field> monetaryFields = List.of(
                Servico.class.getDeclaredField("precoPadrao"),
                Atendimento.class.getDeclaredField("valorTotal"),
                ItemAtendimento.class.getDeclaredField("precoPraticado"),
                Despesa.class.getDeclaredField("valor"));

        for (Field field : monetaryFields) {
            assertEquals(BigDecimal.class, field.getType());
            Column column = field.getAnnotation(Column.class);
            assertNotNull(column);
            assertFalse(column.nullable());
            assertEquals(10, column.precision());
            assertEquals(2, column.scale());
        }
    }

    @Test
    void deveUsarTiposTemporaisCorretosParaDatasEHorarios() throws NoSuchFieldException {
        assertEquals(LocalDateTime.class, Usuario.class.getDeclaredField("criadoEm").getType());
        assertEquals(LocalDateTime.class, Atendimento.class.getDeclaredField("dataHora").getType());
        assertEquals(LocalDate.class, Cliente.class.getDeclaredField("dataNascimento").getType());
        assertEquals(LocalDate.class, Despesa.class.getDeclaredField("data").getType());
    }

    @Test
    void deveMapearColunasTextSemLob() throws NoSuchFieldException {
        Field observacoes = Cliente.class.getDeclaredField("observacoesGerais");
        Field anotacoes = Atendimento.class.getDeclaredField("anotacoesTecnicas");

        for (Field field : List.of(observacoes, anotacoes)) {
            assertEquals(String.class, field.getType());
            assertNull(field.getAnnotation(Lob.class), field.getName() + " não deve usar @Lob no PostgreSQL");
            Column column = field.getAnnotation(Column.class);
            assertNotNull(column);
            assertEquals("TEXT", column.columnDefinition());
            assertTrue(column.nullable());
        }
    }

    @Test
    void deveMapearStatusAtendimentoEEnumString() throws NoSuchFieldException {
        assertEquals(
                List.of(StatusAtendimento.AGENDADO, StatusAtendimento.CONCLUIDO, StatusAtendimento.CANCELADO),
                Arrays.asList(StatusAtendimento.values()));

        Field statusField = Atendimento.class.getDeclaredField("status");
        Enumerated enumerated = statusField.getAnnotation(Enumerated.class);
        assertNotNull(enumerated);
        assertEquals(EnumType.STRING, enumerated.value());

        Column column = statusField.getAnnotation(Column.class);
        assertNotNull(column);
        assertFalse(column.nullable());
        assertEquals(50, column.length());
    }

    @Test
    void deveSincronizarComposicaoBidirecionalAtendimentoEItemAtendimento() throws NoSuchFieldException {
        Field itensField = Atendimento.class.getDeclaredField("itens");
        OneToMany oneToMany = itensField.getAnnotation(OneToMany.class);
        assertNotNull(oneToMany);
        assertEquals("atendimento", oneToMany.mappedBy());
        assertTrue(Arrays.asList(oneToMany.cascade()).contains(CascadeType.ALL));
        assertTrue(oneToMany.orphanRemoval());

        Atendimento atendimento = Atendimento.builder().build();
        ItemAtendimento item = ItemAtendimento.builder()
                .precoPraticado(new BigDecimal("120.00"))
                .build();

        atendimento.adicionarItem(item);
        assertEquals(1, atendimento.getItens().size());
        assertSame(atendimento, item.getAtendimento());

        atendimento.removerItem(item);
        assertTrue(atendimento.getItens().isEmpty());
        assertNull(item.getAtendimento());
    }

    @Test
    void deveAplicarValoresPadraoNoPrePersist() throws Exception {
        Usuario usuario = new Usuario();
        Method usuarioPrePersist = Usuario.class.getDeclaredMethod("prePersist");
        assertNotNull(usuarioPrePersist.getAnnotation(PrePersist.class));
        usuarioPrePersist.setAccessible(true);
        usuarioPrePersist.invoke(usuario);
        assertNotNull(usuario.getCriadoEm());

        Atendimento atendimento = new Atendimento();
        atendimento.setStatus(null);
        atendimento.setValorTotal(null);
        Method atendimentoPrePersist = Atendimento.class.getDeclaredMethod("prePersist");
        assertNotNull(atendimentoPrePersist.getAnnotation(PrePersist.class));
        atendimentoPrePersist.setAccessible(true);
        atendimentoPrePersist.invoke(atendimento);
        assertEquals(StatusAtendimento.AGENDADO, atendimento.getStatus());
        assertEquals(new BigDecimal("0.00"), atendimento.getValorTotal());
    }

    @Test
    void deveManterEqualsEHashCodeSegurosParaProxiesJpa() {
        Usuario semId1 = Usuario.builder().email("a@juju.com").build();
        Usuario semId2 = Usuario.builder().email("a@juju.com").build();

        assertEquals(semId1, semId1);
        assertNotEquals(semId1, semId2);

        int hashAntes = semId1.hashCode();
        semId1.setId(10L);
        semId2.setId(10L);
        assertEquals(hashAntes, semId1.hashCode());
        assertEquals(semId1, semId2);

        semId2.setId(20L);
        assertNotEquals(semId1, semId2);
    }

    @Test
    void deveValidarRegrasDeJakartaValidationEOpcionais() {
        Usuario usuarioValido = Usuario.builder()
                .nome("Juju Cabeleireira")
                .email("juju@salao.com")
                .senhaHash("$2a$10$hashvalido")
                .criadoEm(LocalDateTime.now())
                .build();
        assertTrue(validator.validate(usuarioValido).isEmpty());

        Cliente clienteSemOpcionais = Cliente.builder()
                .usuario(usuarioValido)
                .nome("Maria Silva")
                .telefone("11999998888")
                .build();
        assertTrue(validator.validate(clienteSemOpcionais).isEmpty());

        Servico servicoSemRecorrencia = Servico.builder()
                .usuario(usuarioValido)
                .categoria("Corte")
                .nomeVariacao("Corte Feminino")
                .precoPadrao(new BigDecimal("150.00"))
                .build();
        assertTrue(validator.validate(servicoSemRecorrencia).isEmpty());

        Atendimento atendimentoValido = Atendimento.builder()
                .usuario(usuarioValido)
                .cliente(clienteSemOpcionais)
                .dataHora(LocalDateTime.now())
                .build();
        assertTrue(validator.validate(atendimentoValido).isEmpty());

        ItemAtendimento itemValido = ItemAtendimento.builder()
                .atendimento(atendimentoValido)
                .servico(servicoSemRecorrencia)
                .precoPraticado(new BigDecimal("150.00"))
                .build();
        assertTrue(validator.validate(itemValido).isEmpty());

        Despesa despesaSemCategoria = Despesa.builder()
                .usuario(usuarioValido)
                .descricao("Compra de tintura")
                .valor(new BigDecimal("85.50"))
                .data(LocalDate.now())
                .build();
        assertTrue(validator.validate(despesaSemCategoria).isEmpty());

        Usuario usuarioInvalido = Usuario.builder()
                .nome(" ")
                .email("email-invalido")
                .senhaHash("")
                .criadoEm(null)
                .build();
        Set<ConstraintViolation<Usuario>> violacoesUsuario = validator.validate(usuarioInvalido);
        assertFalse(violacoesUsuario.isEmpty());

        Servico servicoInvalido = Servico.builder()
                .usuario(null)
                .categoria("Coloração")
                .nomeVariacao("Luzes")
                .precoPadrao(new BigDecimal("100.123"))
                .diasRecorrencia(0)
                .build();
        Set<ConstraintViolation<Servico>> violacoesServico = validator.validate(servicoInvalido);
        assertEquals(3, violacoesServico.size());

        Despesa despesaInvalida = Despesa.builder()
                .usuario(usuarioValido)
                .descricao("Aluguel")
                .valor(BigDecimal.ZERO)
                .data(LocalDate.now())
                .build();
        Set<ConstraintViolation<Despesa>> violacoesDespesa = validator.validate(despesaInvalida);
        assertEquals(1, violacoesDespesa.size());
    }
}
