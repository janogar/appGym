package com.entrenamiento.app_entrenamiento.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.entrenamiento.app_entrenamiento.model.CodigoInvitacion;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.CodigoInvitacionRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.support.ApiTest;
import com.jayway.jsonpath.JsonPath;

class CodigoInvitacionControllerTest extends ApiTest {

    private static final String RUTA = "/api/codigos-invitacion";

    @Autowired
    CodigoInvitacionRepository codigos;

    @Autowired
    UsuarioRepository usuarios;

    private CodigoInvitacion codigoDe(Usuario entrenador, String texto, Instant creadoEn) {
        return codigos.save(new CodigoInvitacion(texto, entrenador, creadoEn, creadoEn.plus(Duration.ofDays(7))));
    }

    private Usuario admin() {
        return usuarios.save(new Usuario("Admin", "admin-codigos@test", "x", Rol.ADMIN, true));
    }

    private static MockHttpServletRequestBuilder revocar(int id) {
        return post(RUTA + "/" + id + "/revocar");
    }

    // ---------- POST /api/codigos-invitacion ----------

    @Test
    void generarDa201ConUnCodigoPendienteQueVenceALosSieteDias() throws Exception {
        Usuario entrenador = datos.entrenador();

        String json = mvc.perform(post(RUTA).with(conCredenciales(entrenador)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.codigo").value(org.hamcrest.Matchers.matchesPattern("[A-HJKMNP-Z2-9]{10}")))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.usadoEn").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        int id = JsonPath.read(json, "$.id");
        CodigoInvitacion guardado = codigos.findById(id).orElseThrow();
        assertThat(guardado.getEntrenador().getId()).isEqualTo(entrenador.getId());
        assertThat(guardado.getCodigo()).isEqualTo(JsonPath.read(json, "$.codigo"));
        assertThat(Duration.between(guardado.getCreadoEn(), guardado.getVenceEn())).isEqualTo(Duration.ofDays(7));
    }

    @Test
    void sinCredencialesDa401() throws Exception {
        mvc.perform(post(RUTA)).andExpect(status().isUnauthorized());
        mvc.perform(get(RUTA)).andExpect(status().isUnauthorized());
        mvc.perform(revocar(1)).andExpect(status().isUnauthorized());
    }

    @Test
    void jugadorYAdminReciben403EnLosTresEndpoints() throws Exception {
        Usuario entrenador = datos.entrenador();
        CodigoInvitacion codigo = codigoDe(entrenador, "CODIGO0403", Instant.now());

        for (Usuario otro : new Usuario[] { datos.jugadorDe(entrenador), admin() }) {
            mvc.perform(post(RUTA).with(conCredenciales(otro)))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
            mvc.perform(get(RUTA).with(conCredenciales(otro)))
                    .andExpect(status().isForbidden());
            mvc.perform(revocar(codigo.getId()).with(conCredenciales(otro)))
                    .andExpect(status().isForbidden());
        }
        assertThat(codigos.findById(codigo.getId()).orElseThrow().isRevocado()).isFalse();
    }

    // ---------- GET /api/codigos-invitacion ----------

    @Test
    void listarDevuelveSoloLosPropiosDelMasNuevoAlMasViejo() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario otroEntrenador = datos.entrenador();
        Instant ahora = Instant.now();
        codigoDe(entrenador, "VIEJOAAAA2", ahora.minusSeconds(120));
        codigoDe(entrenador, "NUEVOAAAA2", ahora);
        codigoDe(otroEntrenador, "AJENOAAAA2", ahora);

        mvc.perform(get(RUTA).with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].codigo").value("NUEVOAAAA2"))
                .andExpect(jsonPath("$[1].codigo").value("VIEJOAAAA2"))
                .andExpect(jsonPath("$[0].estado").value("PENDIENTE"));
    }

    // ---------- POST /api/codigos-invitacion/{id}/revocar ----------

    @Test
    void revocarUnoPropioDa200YQuedaRevocado() throws Exception {
        Usuario entrenador = datos.entrenador();
        CodigoInvitacion codigo = codigoDe(entrenador, "REVOCAR002", Instant.now());

        mvc.perform(revocar(codigo.getId()).with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("REVOCADO"))
                .andExpect(jsonPath("$.revocadoEn").isNotEmpty());

        assertThat(codigos.findById(codigo.getId()).orElseThrow().isRevocado()).isTrue();

        mvc.perform(revocar(codigo.getId()).with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("REVOCADO"));
    }

    @Test
    void revocarUnoAjenoOInexistenteDa404() throws Exception {
        Usuario entrenador = datos.entrenador();
        CodigoInvitacion ajeno = codigoDe(datos.entrenador(), "AJENO40402", Instant.now());

        mvc.perform(revocar(ajeno.getId()).with(conCredenciales(entrenador)))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        mvc.perform(revocar(999999).with(conCredenciales(entrenador)))
                .andExpect(status().isNotFound());

        assertThat(codigos.findById(ajeno.getId()).orElseThrow().isRevocado()).isFalse();
    }

    @Test
    void revocarUnoUsadoDa409() throws Exception {
        Usuario entrenador = datos.entrenador();
        CodigoInvitacion codigo = codigoDe(entrenador, "USADO40902", Instant.now());
        ReflectionTestUtils.setField(codigo, "usadoEn", Instant.now());
        codigos.save(codigo);

        mvc.perform(revocar(codigo.getId()).with(conCredenciales(entrenador)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    // ---------- Baja de entrenador (decisión 83) ----------

    // Sus códigos pendientes quedan revocados y no registran a nadie; un usado
    // queda usado y los de otro entrenador no cambian. Al reactivarlo, no vuelven.
    @Test
    void laBajaDelEntrenadorRevocaSusCodigosPendientesYNoVuelvenAlReactivarlo() throws Exception {
        Usuario entrenador = datos.entrenador();
        Usuario otroEntrenador = datos.entrenador();
        Usuario admin = admin();
        Instant ahora = Instant.now();
        codigoDe(entrenador, "BAJAPEND02", ahora);
        CodigoInvitacion usado = codigoDe(entrenador, "BAJAUSAD02", ahora.minusSeconds(60));
        ReflectionTestUtils.setField(usado, "usadoEn", ahora.minusSeconds(30));
        codigos.save(usado);
        CodigoInvitacion ajeno = codigoDe(otroEntrenador, "BAJAAJEN02", ahora);

        mvc.perform(post("/api/entrenadores/" + entrenador.getId() + "/desactivar").with(conCredenciales(admin)))
                .andExpect(status().isOk());

        mvc.perform(post("/api/registro").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Ana","apellido":"Pérez","email":"ana@baja.test","password":"1234567890",
                                 "codigo":"BAJAPEND02"}
                                """))
                .andExpect(status().isBadRequest());
        assertThat(usuarios.findByEmail("ana@baja.test")).isEmpty();
        assertThat(codigos.findById(ajeno.getId()).orElseThrow().isRevocado()).isFalse();

        mvc.perform(post("/api/entrenadores/" + entrenador.getId() + "/reactivar").with(conCredenciales(admin)))
                .andExpect(status().isOk());
        mvc.perform(get(RUTA).with(conCredenciales(entrenador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].codigo").value("BAJAPEND02"))
                .andExpect(jsonPath("$[0].estado").value("REVOCADO"))
                .andExpect(jsonPath("$[1].codigo").value("BAJAUSAD02"))
                .andExpect(jsonPath("$[1].estado").value("USADO"))
                .andExpect(jsonPath("$[1].revocadoEn").doesNotExist());
    }
}
