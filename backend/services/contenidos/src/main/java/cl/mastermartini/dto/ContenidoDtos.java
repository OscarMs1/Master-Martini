package cl.mastermartini.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

/** JSON de contenidos de "Aprende" (ver docs/API.md). */
public final class ContenidoDtos {
  private ContenidoDtos() {}

  /** Rutas del backend (/api/v1/...) o URL https completas. */
  public static final String URL = "(/api/v1/[A-Za-z0-9._~/-]+|https://[^\\s\"<>]+)";

  public record ContenidoDto(
      Long id, String slug, String tipo, String titulo, String categoria, String duracion,
      String dificultad, String descripcion, List<String> pasos, List<String> ingredientes,
      List<Long> productosIds, String imagenUrl, String videoUrl, String fuenteUrl, String autor,
      boolean nuevo, boolean publicado, Instant creado, Instant actualizado) {}

  /** Mismos campos que el DTO salvo id, creado y actualizado (se ignoran si el cliente los reenvía). */
  @JsonIgnoreProperties(value = {"id", "creado", "actualizado"})
  public record ContenidoRequest(
      @Size(max = 80) @Pattern(regexp = "[a-z0-9]+(?:-[a-z0-9]+)*", message = "solo minúsculas, números y guiones")
          String slug,
      @NotBlank @Pattern(regexp = "TECNICA|RECETA|CURSO") String tipo,
      @NotBlank @Size(min = 3, max = 120) String titulo,
      @NotBlank @Size(min = 2, max = 40) String categoria,
      @Size(max = 40) String duracion,
      @NotBlank @Pattern(regexp = "FACIL|MEDIO|AVANZADO") String dificultad,
      @NotBlank @Size(min = 10, max = 2000) String descripcion,
      @NotNull @Size(min = 1, max = 20) List<@NotBlank @Size(max = 600) String> pasos,
      @Size(max = 40) List<@NotBlank @Size(max = 200) String> ingredientes,
      @Size(max = 30) List<@NotNull @Positive Long> productosIds,
      @Size(max = 500) @Pattern(regexp = URL, message = "debe ser /api/v1/... o https://...") String imagenUrl,
      @Size(max = 500) @Pattern(regexp = URL, message = "debe ser /api/v1/... o https://...") String videoUrl,
      @Size(max = 500) @Pattern(regexp = URL, message = "debe ser /api/v1/... o https://...") String fuenteUrl,
      @Size(max = 80) String autor,
      Boolean nuevo,
      Boolean publicado) {}
}
