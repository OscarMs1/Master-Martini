package cl.mastermartini.security;
import cl.mastermartini.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
@WebMvcTest(controllers=SeguridadTest.Probe.class,properties={"app.frontend-origin=http://127.0.0.1:5173","app.jwt-secret=secreto-de-pruebas-con-mas-de-32-caracteres"})
@Import({SecurityConfig.class, TokenService.class, IpCliente.class,SeguridadTest.Probe.class})
class SeguridadTest {
 @Autowired MockMvc mvc;
 @MockitoBean UsuarioRepository usuarios;
 @RestController static class Probe {
  @GetMapping("/api/v1/admin/probe") String admin(){return "ok";}
  @PostMapping("/api/v1/admin/probe") String write(){return "ok";}
  @GetMapping({"/api/v1/contenidos","/api/v1/contenidos/{slug}","/api/v1/asesorias","/api/v1/asesorias/mis-solicitudes"}) String contenidos(){return "ok";}
  @PostMapping({"/api/v1/asesorias/{id}/solicitudes","/api/v1/admin/videos/archivo"}) String solicitar(){return "ok";}
  @PatchMapping("/api/v1/admin/pedidos/{id}/estado") String estado(){return "ok";}
 }
 @Test void contenidosYAsesoriasSeLeenSinCuenta() throws Exception {
  mvc.perform(get("/api/v1/contenidos")).andExpect(status().isOk());
  mvc.perform(get("/api/v1/contenidos/v-templado")).andExpect(status().isOk());
  mvc.perform(get("/api/v1/asesorias")).andExpect(status().isOk());
 }
 @Test void solicitarAsesoriaExigeSesion() throws Exception {
  mvc.perform(post("/api/v1/asesorias/1/solicitudes")).andExpect(status().isUnauthorized());
  mvc.perform(get("/api/v1/asesorias/mis-solicitudes")).andExpect(status().isUnauthorized());
  mvc.perform(post("/api/v1/asesorias/1/solicitudes").with(user("cliente").roles("CLIENTE"))).andExpect(status().isOk());
 }
 @Test void estadoDePedidoYVideosSoloAdmin() throws Exception {
  mvc.perform(patch("/api/v1/admin/pedidos/1/estado")).andExpect(status().isUnauthorized());
  mvc.perform(patch("/api/v1/admin/pedidos/1/estado").with(user("cliente").roles("CLIENTE"))).andExpect(status().isForbidden());
  mvc.perform(patch("/api/v1/admin/pedidos/1/estado").with(user("admin").roles("ADMINISTRADOR"))).andExpect(status().isOk());
  mvc.perform(post("/api/v1/admin/videos/archivo").with(user("cliente").roles("CLIENTE"))).andExpect(status().isForbidden());
 }
 @Test void anonimoNoAccede() throws Exception {mvc.perform(get("/api/v1/admin/probe")).andExpect(status().isUnauthorized());}
 @Test void clienteNoAdmin() throws Exception {mvc.perform(get("/api/v1/admin/probe").with(user("cliente").roles("CLIENTE"))).andExpect(status().isForbidden());}
 @Test void adminPuedeEscribir() throws Exception {mvc.perform(post("/api/v1/admin/probe").with(user("admin").roles("ADMINISTRADOR"))).andExpect(status().isOk());}
 @Test void unaCookieDeSesionNoAutentica() throws Exception {mvc.perform(get("/api/v1/admin/probe").cookie(new jakarta.servlet.http.Cookie("JSESSIONID","robada"))).andExpect(status().isUnauthorized());}
 @Test void noSeCreanSesiones() throws Exception {mvc.perform(get("/api/v1/admin/probe")).andExpect(request().sessionAttributeDoesNotExist("SPRING_SECURITY_CONTEXT"));}
}
