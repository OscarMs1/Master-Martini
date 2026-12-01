package cl.mastermartini.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * Videos. Con S3 el cliente (web o app) pide una URL firmada y sube el archivo directo al bucket.
 * Sin S3 (desarrollo local) el administrador sube el video a este servicio (máx. 60 MB) y queda en
 * el volumen "uploads". Además se incluyen videos de ejemplo dentro del jar (resources/videos).
 */
@Service
public class VideoService {
  public static final long MAX_BYTES = 200L * 1024 * 1024;
  public static final long MAX_BYTES_LOCAL = 60L * 1024 * 1024;
  private static final Map<String, String> EXTENSION = Map.of("video/mp4", "mp4", "video/webm", "webm", "video/quicktime", "mov");
  private static final String NOMBRE = "[a-f0-9-]{36}\\.(mp4|webm|mov)";
  /** Videos de ejemplo incluidos en el jar (por ejemplo templado-chocolate.mp4). */
  private static final String NOMBRE_INCLUIDO = "[a-z0-9]+(-[a-z0-9]+)*\\.(mp4|webm)";
  private static final Duration VIGENCIA = Duration.ofMinutes(15);
  private final AlmacenS3 s3;
  private final Path root;

  public VideoService(AlmacenS3 s3, @Value("${app.upload-directory}") String directory) throws IOException {
    this.s3 = s3;
    root = Path.of(directory).toAbsolutePath().normalize();
    Files.createDirectories(root);
  }

  public record Subida(String subida, String metodo, Map<String, String> cabeceras, String url, long expiraEnSegundos) {}

  /** Lo que se entrega al pedir un video: archivo (local o incluido) o redirección a S3. */
  public record Video(Resource archivo, String tipo, String redireccion) {}

  public Subida prepararSubida(String tipo, long tamano) {
    if (!s3.activo()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "La subida de videos requiere S3 (configura S3_BUCKET).");
    String ext = tipo == null ? null : EXTENSION.get(tipo.toLowerCase(Locale.ROOT));
    if (ext == null) throw invalid("Selecciona un video MP4, WEBM o MOV.");
    if (tamano < 1 || tamano > MAX_BYTES) throw invalid("El video debe pesar como máximo 200 MB.");
    String nombre = UUID.randomUUID() + "." + ext;
    String tipoNormal = tipo.toLowerCase(Locale.ROOT);
    String url = s3.firmarSubida("videos/" + nombre, tipoNormal, tamano, VIGENCIA);
    return new Subida(url, "PUT", Map.of("Content-Type", tipoNormal), "/api/v1/videos/" + nombre, VIGENCIA.toSeconds());
  }

  /**
   * Subida directa (multipart) de un MP4 o WEBM de hasta 60 MB. Se comprueba la firma del archivo,
   * no solo la extensión. Con S3 activo también funciona: el servicio lo sube al bucket.
   */
  public String guardar(MultipartFile file) throws IOException {
    if (file == null || file.isEmpty() || file.getSize() > MAX_BYTES_LOCAL) throw invalid("El video debe pesar como máximo 60 MB.");
    String original = Objects.requireNonNullElse(file.getOriginalFilename(), "").toLowerCase(Locale.ROOT);
    if (original.length() > 180 || original.contains("/") || original.contains("\\") || !original.matches(".+\\.(mp4|webm)"))
      throw invalid("Selecciona un video MP4 o WEBM con nombre válido.");
    byte[] cabecera;
    try (InputStream in = file.getInputStream()) { cabecera = in.readNBytes(12); }
    String ext = formato(cabecera);
    if (ext == null || !original.endsWith("." + ext)) throw invalid("El archivo no es un video MP4 o WEBM válido.");
    String nombre = UUID.randomUUID() + "." + ext;
    if (s3.activo()) {
      s3.subir("videos/" + nombre, file.getBytes(), "video/" + ext);
    } else {
      try (InputStream in = file.getInputStream()) { Files.copy(in, root.resolve(nombre)); }
    }
    return "/api/v1/videos/" + nombre;
  }

  /** "mp4" si tiene la caja ftyp, "webm" si empieza con la cabecera EBML; si no, null. */
  static String formato(byte[] b) {
    if (b.length >= 8 && b[4] == 'f' && b[5] == 't' && b[6] == 'y' && b[7] == 'p') return "mp4";
    if (b.length >= 4 && (b[0] & 0xFF) == 0x1A && (b[1] & 0xFF) == 0x45 && (b[2] & 0xFF) == 0xDF && (b[3] & 0xFF) == 0xA3) return "webm";
    return null;
  }

  public Video obtener(String nombre) {
    if (nombre.matches(NOMBRE_INCLUIDO)) {
      var incluido = new ClassPathResource("videos/" + nombre);
      if (incluido.exists()) return new Video(incluido, tipo(nombre), null);
    }
    if (!nombre.matches(NOMBRE)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    if (s3.activo()) return new Video(null, null, s3.url("videos/" + nombre));
    Path path = root.resolve(nombre).normalize();
    if (!path.startsWith(root) || !Files.isRegularFile(path)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    return new Video(new FileSystemResource(path), tipo(nombre), null);
  }

  public String urlPublica(String nombre) {
    if (!s3.activo() || !nombre.matches(NOMBRE)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    return s3.url("videos/" + nombre);
  }

  private static String tipo(String nombre) {
    return nombre.endsWith(".webm") ? "video/webm" : nombre.endsWith(".mov") ? "video/quicktime" : "video/mp4";
  }

  private ResponseStatusException invalid(String m) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, m); }
}
