package cl.mastermartini.service;

import cl.mastermartini.dto.AsesoriaDtos.*;
import cl.mastermartini.model.Asesoria;
import cl.mastermartini.model.SolicitudAsesoria;
import cl.mastermartini.repository.AsesoriaRepository;
import cl.mastermartini.repository.SolicitudAsesoriaRepository;
import cl.mastermartini.security.Actor;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Ofertas de asesoría y solicitudes de los clientes. */
@Service
public class AsesoriaService {
  public static final String PENDIENTE = "PENDIENTE", CONFIRMADA = "CONFIRMADA", REALIZADA = "REALIZADA",
      CANCELADA = "CANCELADA";
  /** Transiciones permitidas. REALIZADA y CANCELADA son finales. */
  private static final Map<String, Set<String>> TRANSICIONES = Map.of(
      PENDIENTE, Set.of(CONFIRMADA, CANCELADA),
      CONFIRMADA, Set.of(REALIZADA, CANCELADA),
      REALIZADA, Set.of(),
      CANCELADA, Set.of());
  private static final int DIAS_MAXIMOS = 90;

  private final AsesoriaRepository asesorias;
  private final SolicitudAsesoriaRepository solicitudes;
  private final ZoneId zona;
  private final Clock reloj;

  @org.springframework.beans.factory.annotation.Autowired
  public AsesoriaService(AsesoriaRepository asesorias, SolicitudAsesoriaRepository solicitudes,
      @Value("${app.zona-horaria:America/Santiago}") String zona) {
    this(asesorias, solicitudes, ZoneId.of(zona), Clock.systemUTC());
  }

  /** Constructor para pruebas con un reloj fijo. */
  public AsesoriaService(AsesoriaRepository asesorias, SolicitudAsesoriaRepository solicitudes, ZoneId zona, Clock reloj) {
    this.asesorias = asesorias;
    this.solicitudes = solicitudes;
    this.zona = zona;
    this.reloj = reloj;
  }

  // ---------- Ofertas ----------

  public List<AsesoriaDto> activas() {
    return asesorias.findByActivaTrueOrderByIdAsc().stream().map(AsesoriaService::dto).toList();
  }

  public List<AsesoriaDto> todas() {
    return asesorias.findAll(org.springframework.data.domain.Sort.by("id")).stream().map(AsesoriaService::dto).toList();
  }

  @Transactional
  public AsesoriaDto guardar(Long id, AsesoriaRequest r) {
    Asesoria a = id == null ? new Asesoria() : asesorias.findById(id).orElseThrow(AsesoriaService::asesoriaNoEncontrada);
    a.setTitulo(r.titulo().trim());
    a.setDescripcion(r.descripcion().trim());
    a.setModalidad(r.modalidad());
    a.setDuracionMinutos(r.duracionMinutos());
    a.setActiva(r.activa() == null || r.activa());
    return dto(asesorias.saveAndFlush(a));
  }

  /** Si ya tiene solicitudes no se borra (se conservan para el historial): se desactiva. */
  @Transactional
  public void eliminar(Long id) {
    Asesoria a = asesorias.findById(id).orElseThrow(AsesoriaService::asesoriaNoEncontrada);
    if (solicitudes.existsByAsesoria_Id(id)) {
      a.setActiva(false);
      asesorias.saveAndFlush(a);
    } else {
      asesorias.delete(a);
    }
  }

  // ---------- Solicitudes ----------

  @Transactional
  public SolicitudDto solicitar(Long asesoriaId, SolicitudRequest r, String nombre, String email) {
    Long usuario = Actor.id();
    if (usuario == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Inicia sesión para continuar.");
    if (email == null || email.isBlank())
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se pudo identificar el correo de tu cuenta.");
    Asesoria a = asesorias.findById(asesoriaId).filter(Asesoria::isActiva)
        .orElseThrow(AsesoriaService::asesoriaNoEncontrada);
    if (!a.getModalidad().equals("AMBAS") && !a.getModalidad().equals(r.modalidad()))
      throw campo("modalidad", "Esta asesoría solo se ofrece en modalidad " + a.getModalidad().toLowerCase(Locale.ROOT) + ".");
    validarFecha(r.fechaPreferida());
    if (solicitudes.existsByUsuarioIdAndAsesoria_IdAndEstadoIn(usuario, asesoriaId, List.of(PENDIENTE)))
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya tienes una solicitud pendiente para esta asesoría.");
    Instant ahora = Instant.now(reloj);
    SolicitudAsesoria s = new SolicitudAsesoria();
    s.setAsesoria(a);
    s.setUsuarioId(usuario);
    s.setNombre(nombre == null || nombre.isBlank() ? email : recortar(nombre.trim(), 120));
    s.setEmail(recortar(email.trim(), 120));
    s.setTelefono(r.telefono().trim());
    s.setFechaPreferida(r.fechaPreferida());
    s.setHorario(r.horario());
    s.setModalidad(r.modalidad());
    s.setMensaje(r.mensaje() == null || r.mensaje().isBlank() ? null : r.mensaje().trim());
    s.setEstado(PENDIENTE);
    s.setCreado(ahora);
    s.setActualizado(ahora);
    return dto(solicitudes.saveAndFlush(s));
  }

  /** Día hábil (lunes a viernes) desde mañana y hasta 90 días, en la zona horaria del negocio. */
  void validarFecha(LocalDate fecha) {
    LocalDate hoy = LocalDate.now(reloj.withZone(zona));
    if (!fecha.isAfter(hoy)) throw campo("fechaPreferida", "Elige una fecha desde mañana.");
    if (fecha.isAfter(hoy.plusDays(DIAS_MAXIMOS)))
      throw campo("fechaPreferida", "Elige una fecha dentro de los próximos " + DIAS_MAXIMOS + " días.");
    if (fecha.getDayOfWeek() == DayOfWeek.SATURDAY || fecha.getDayOfWeek() == DayOfWeek.SUNDAY)
      throw campo("fechaPreferida", "Elige un día hábil (lunes a viernes).");
  }

  public List<SolicitudDto> propias() {
    return solicitudes.findByUsuarioIdOrderByCreadoDesc(Actor.id()).stream().map(AsesoriaService::dto).toList();
  }

  @Transactional
  public SolicitudDto cancelarPropia(Long id) {
    SolicitudAsesoria s = solicitudes.findById(id)
        .filter(x -> Objects.equals(x.getUsuarioId(), Actor.id()))
        .orElseThrow(AsesoriaService::solicitudNoEncontrada);
    cambiarEstado(s, CANCELADA);
    s.setActualizado(Instant.now(reloj));
    return dto(solicitudes.saveAndFlush(s));
  }

  public List<SolicitudDto> solicitudes(String estado) {
    if (estado == null || estado.isBlank())
      return solicitudes.findAllByOrderByCreadoDesc().stream().map(AsesoriaService::dto).toList();
    if (!TRANSICIONES.containsKey(estado))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Estado inválido: usa PENDIENTE, CONFIRMADA, REALIZADA o CANCELADA.");
    return solicitudes.findByEstadoOrderByCreadoDesc(estado).stream().map(AsesoriaService::dto).toList();
  }

  /**
   * Cambio de estado del administrador. Repetir el estado actual (no final) solo actualiza la nota;
   * una transición no permitida responde 409.
   */
  @Transactional
  public SolicitudDto actualizar(Long id, CambioEstadoSolicitud r) {
    SolicitudAsesoria s = solicitudes.findById(id).orElseThrow(AsesoriaService::solicitudNoEncontrada);
    if (!r.estado().equals(s.getEstado()) || TRANSICIONES.get(s.getEstado()).isEmpty()) cambiarEstado(s, r.estado());
    if (r.notaAdmin() != null) s.setNotaAdmin(r.notaAdmin().isBlank() ? null : r.notaAdmin().trim());
    s.setActualizado(Instant.now(reloj));
    return dto(solicitudes.saveAndFlush(s));
  }

  static boolean transicionValida(String desde, String hacia) {
    return TRANSICIONES.getOrDefault(desde, Set.of()).contains(hacia);
  }

  private static void cambiarEstado(SolicitudAsesoria s, String nuevo) {
    String actual = s.getEstado();
    if (!transicionValida(actual, nuevo)) {
      String detalle = TRANSICIONES.getOrDefault(actual, Set.of()).isEmpty()
          ? "La solicitud está " + actual.toLowerCase(Locale.ROOT) + " y ya no se puede modificar."
          : "No se puede pasar de " + actual + " a " + nuevo + ". Desde " + actual + " solo se permite: "
              + String.join(", ", new TreeSet<>(TRANSICIONES.get(actual))) + ".";
      throw new ResponseStatusException(HttpStatus.CONFLICT, detalle);
    }
    s.setEstado(nuevo);
  }

  private static String recortar(String v, int max) {
    return v.length() <= max ? v : v.substring(0, max);
  }

  private static ResponseStatusException campo(String campo, String mensaje) {
    return new CampoInvalido(campo, mensaje);
  }

  private static ResponseStatusException asesoriaNoEncontrada() {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, "Asesoría no encontrada.");
  }

  private static ResponseStatusException solicitudNoEncontrada() {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, "Solicitud no encontrada.");
  }

  public static AsesoriaDto dto(Asesoria a) {
    return new AsesoriaDto(a.getId(), a.getTitulo(), a.getDescripcion(), a.getModalidad(), a.getDuracionMinutos(), a.isActiva());
  }

  public static SolicitudDto dto(SolicitudAsesoria s) {
    return new SolicitudDto(s.getId(), s.getAsesoria().getId(), s.getAsesoria().getTitulo(), s.getUsuarioId(),
        s.getNombre(), s.getEmail(), s.getTelefono(), s.getFechaPreferida(), s.getHorario(), s.getModalidad(),
        s.getMensaje(), s.getEstado(), s.getNotaAdmin(), s.getCreado(), s.getActualizado());
  }

  /** Error 400 asociado a un campo: se responde como {"message", "fields": {campo: error}}. */
  public static class CampoInvalido extends ResponseStatusException {
    private final String campo;

    public CampoInvalido(String campo, String mensaje) {
      super(HttpStatus.BAD_REQUEST, mensaje);
      this.campo = campo;
    }

    public String getCampo() { return campo; }
  }
}
