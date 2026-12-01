package cl.mastermartini.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;

/** JSON de asesorías y solicitudes (ver docs/API.md). */
public final class AsesoriaDtos {
  private AsesoriaDtos() {}

  public record AsesoriaDto(
      Long id, String titulo, String descripcion, String modalidad, int duracionMinutos, boolean activa) {}

  @JsonIgnoreProperties(value = {"id"})
  public record AsesoriaRequest(
      @NotBlank @Size(min = 3, max = 120) String titulo,
      @NotBlank @Size(min = 10, max = 1000) String descripcion,
      @NotBlank @Pattern(regexp = "VIDEOLLAMADA|PRESENCIAL|AMBAS") String modalidad,
      @Min(15) @Max(480) int duracionMinutos,
      Boolean activa) {}

  public record SolicitudRequest(
      @NotNull LocalDate fechaPreferida,
      @NotBlank @Pattern(regexp = "MANANA|TARDE") String horario,
      @NotBlank @Pattern(regexp = "VIDEOLLAMADA|PRESENCIAL") String modalidad,
      @NotBlank @Pattern(regexp = "[+0-9 -]{8,16}", message = "usa entre 8 y 16 dígitos, +, espacios o guiones")
          String telefono,
      @Size(max = 1000) String mensaje) {}

  public record CambioEstadoSolicitud(
      @NotBlank @Pattern(regexp = "PENDIENTE|CONFIRMADA|REALIZADA|CANCELADA") String estado,
      @Size(max = 500) String notaAdmin) {}

  public record SolicitudDto(
      Long id, Long asesoriaId, String asesoriaTitulo, Long usuarioId, String nombre, String email,
      String telefono, LocalDate fechaPreferida, String horario, String modalidad, String mensaje,
      String estado, String notaAdmin, Instant creado, Instant actualizado) {}
}
