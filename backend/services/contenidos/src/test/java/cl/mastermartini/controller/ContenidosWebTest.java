package cl.mastermartini.controller;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import cl.mastermartini.config.CampoInvalidoHandler;
import cl.mastermartini.security.InternalSecurity;
import cl.mastermartini.service.AsesoriaService;
import cl.mastermartini.service.ContenidoService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {ContenidoController.class, AsesoriaController.class},
    properties = {"app.domain=true", "app.service-key=clave-interna-exclusiva-para-pruebas-2026"})
@Import({InternalSecurity.class, CampoInvalidoHandler.class, cl.mastermartini.config.ApiExceptionHandler.class})
class ContenidosWebTest {
  private static final String KEY = "clave-interna-exclusiva-para-pruebas-2026";
  private static final String SOLICITUD =
      "{\"fechaPreferida\":\"2026-12-10\",\"horario\":\"MANANA\",\"modalidad\":\"VIDEOLLAMADA\",\"telefono\":\"+56912345678\"}";
  @Autowired MockMvc mvc;
  @MockitoBean ContenidoService contenidos;
  @MockitoBean AsesoriaService asesorias;

  @Test void lecturaPublicaConClaveInterna() throws Exception {
    when(contenidos.publicados(null)).thenReturn(List.of());
    mvc.perform(get("/api/v1/contenidos").header("X-Service-Key", KEY)).andExpect(status().isOk());
    mvc.perform(get("/api/v1/asesorias").header("X-Service-Key", KEY)).andExpect(status().isOk());
  }

  @Test void sinClaveInternaNoResponde() throws Exception {
    mvc.perform(get("/api/v1/contenidos")).andExpect(status().isUnauthorized());
  }

  @Test void solicitarExigeUsuario() throws Exception {
    mvc.perform(post("/api/v1/asesorias/1/solicitudes").header("X-Service-Key", KEY)
        .contentType(MediaType.APPLICATION_JSON).content(SOLICITUD)).andExpect(status().isForbidden());
    mvc.perform(get("/api/v1/asesorias/mis-solicitudes").header("X-Service-Key", KEY)).andExpect(status().isForbidden());
  }

  @Test void solicitarConUsuarioRecibeNombreYCorreoDelGateway() throws Exception {
    mvc.perform(post("/api/v1/asesorias/1/solicitudes").header("X-Service-Key", KEY)
        .header("X-User-Id", "5").header("X-User-Role", "CLIENTE")
        .header("X-User-Name", "Ana%20P%C3%A9rez").header("X-User-Email", "ana%40correo.cl")
        .contentType(MediaType.APPLICATION_JSON).content(SOLICITUD)).andExpect(status().isCreated());
    verify(asesorias).solicitar(eq(1L), any(), eq("Ana Pérez"), eq("ana@correo.cl"));
  }

  @Test void validacionDevuelveCampos() throws Exception {
    mvc.perform(post("/api/v1/asesorias/1/solicitudes").header("X-Service-Key", KEY)
        .header("X-User-Id", "5").header("X-User-Role", "CLIENTE")
        .contentType(MediaType.APPLICATION_JSON).content("{\"fechaPreferida\":\"2026-12-10\",\"horario\":\"NOCHE\",\"modalidad\":\"VIDEOLLAMADA\",\"telefono\":\"1\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.fields.horario").exists())
        .andExpect(jsonPath("$.fields.telefono").exists());
  }

  @Test void reglaDeNegocioPorCampoUsaElMismoFormato() throws Exception {
    when(asesorias.solicitar(anyLong(), any(), any(), any()))
        .thenThrow(new AsesoriaService.CampoInvalido("fechaPreferida", "Elige un día hábil (lunes a viernes)."));
    mvc.perform(post("/api/v1/asesorias/1/solicitudes").header("X-Service-Key", KEY)
        .header("X-User-Id", "5").header("X-User-Role", "CLIENTE")
        .contentType(MediaType.APPLICATION_JSON).content(SOLICITUD))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.fields.fechaPreferida").value("Elige un día hábil (lunes a viernes)."));
  }

  @Test void adminExigeRolAdministrador() throws Exception {
    mvc.perform(get("/api/v1/admin/contenidos").header("X-Service-Key", KEY).header("X-User-Id", "5").header("X-User-Role", "CLIENTE"))
        .andExpect(status().isForbidden());
    mvc.perform(get("/api/v1/admin/contenidos").header("X-Service-Key", KEY).header("X-User-Id", "1").header("X-User-Role", "ADMINISTRADOR"))
        .andExpect(status().isOk());
    mvc.perform(patch("/api/v1/admin/asesorias/solicitudes/3").header("X-Service-Key", KEY).header("X-User-Id", "1").header("X-User-Role", "ADMINISTRADOR")
        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"CONFIRMADA\"}")).andExpect(status().isOk());
  }

  @Test void contenidoAceptaCamposDeSoloLecturaYRechazaDesconocidos() throws Exception {
    String base = "\"tipo\":\"RECETA\",\"titulo\":\"Torta\",\"categoria\":\"Pastelería\",\"dificultad\":\"FACIL\","
        + "\"descripcion\":\"Descripción de prueba\",\"pasos\":[\"Hornear\"]";
    when(contenidos.guardar(any(), any())).thenReturn(new cl.mastermartini.dto.ContenidoDtos.ContenidoDto(
        3L, "torta", "RECETA", "Torta", "Pastelería", null, "FACIL", "Descripción de prueba", List.of("Hornear"),
        List.of(), List.of(), null, null, null, "Contenido académico", false, true, null, null));
    mvc.perform(post("/api/v1/admin/contenidos").header("X-Service-Key", KEY).header("X-User-Id", "1").header("X-User-Role", "ADMINISTRADOR")
        .contentType(MediaType.APPLICATION_JSON).content("{\"id\":3,\"creado\":\"2026-12-01T12:00:00Z\"," + base + "}"))
        .andExpect(status().isCreated());
    mvc.perform(post("/api/v1/admin/contenidos").header("X-Service-Key", KEY).header("X-User-Id", "1").header("X-User-Role", "ADMINISTRADOR")
        .contentType(MediaType.APPLICATION_JSON).content("{\"inventado\":1," + base + "}"))
        .andExpect(status().isBadRequest());
    mvc.perform(post("/api/v1/admin/contenidos").header("X-Service-Key", KEY).header("X-User-Id", "1").header("X-User-Role", "ADMINISTRADOR")
        .contentType(MediaType.APPLICATION_JSON).content("{\"videoUrl\":\"javascript:alert(1)\"," + base + "}"))
        .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.videoUrl").exists());
  }
}
