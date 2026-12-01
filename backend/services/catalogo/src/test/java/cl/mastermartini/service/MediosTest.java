package cl.mastermartini.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.*;
import java.time.Duration;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

class MediosTest {
  @TempDir Path dir;

  private MockMultipartFile png() throws Exception {
    var out = new ByteArrayOutputStream();
    ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB), "png", out);
    return new MockMultipartFile("archivo", "foto.png", "image/png", out.toByteArray());
  }

  @Test void sinBucketLaImagenQuedaEnDisco() throws Exception {
    var service = new ImagenService(dir.toString(), new AlmacenS3("", "us-east-1", "", "", ""));
    String ref = service.guardar(png());
    assertTrue(ref.startsWith("/api/v1/imagenes/"));
    assertFalse(service.enS3());
    assertTrue(Files.isRegularFile(service.obtener(ref.substring("/api/v1/imagenes/".length()))));
  }

  @Test void conBucketLaImagenSeSubeAS3YConservaLaReferencia() throws Exception {
    var s3 = mock(AlmacenS3.class);
    when(s3.activo()).thenReturn(true);
    when(s3.url(anyString())).thenAnswer(i -> "https://cdn.test/" + i.getArgument(0));
    var service = new ImagenService(dir.toString(), s3);
    String ref = service.guardar(png());
    String nombre = ref.substring("/api/v1/imagenes/".length());
    verify(s3).subir(eq("imagenes/" + nombre), any(), eq("image/png"));
    assertEquals("https://cdn.test/imagenes/" + nombre, service.urlS3(nombre));
    try (var archivos = Files.list(dir)) { assertEquals(0, archivos.count()); }
    when(s3.existe("imagenes/" + nombre)).thenReturn(false);
    assertThrows(ResponseStatusException.class, () -> service.validarReferencia(ref));
  }

  @Test void videoPideUrlFirmadaYValidaTipoYTamano() throws Exception {
    var s3 = mock(AlmacenS3.class);
    when(s3.activo()).thenReturn(true);
    when(s3.firmarSubida(anyString(), anyString(), anyLong(), any(Duration.class))).thenReturn("https://bucket/firmada");
    var videos = new VideoService(s3, dir.toString());
    var subida = videos.prepararSubida("video/MP4", 1000);
    assertEquals("PUT", subida.metodo());
    assertEquals("video/mp4", subida.cabeceras().get("Content-Type"));
    assertTrue(subida.url().matches("/api/v1/videos/[a-f0-9-]{36}\\.mp4"));
    assertThrows(ResponseStatusException.class, () -> videos.prepararSubida("application/pdf", 1000));
    assertThrows(ResponseStatusException.class, () -> videos.prepararSubida("video/mp4", VideoService.MAX_BYTES + 1));
    assertThrows(ResponseStatusException.class, () -> videos.urlPublica("../secreto.mp4"));
  }

  @Test void sinBucketLosVideosNoEstanDisponibles() throws Exception {
    var videos = new VideoService(new AlmacenS3("", "us-east-1", "", "", ""), dir.toString());
    var e = assertThrows(ResponseStatusException.class, () -> videos.prepararSubida("video/mp4", 1000));
    assertEquals(HttpStatus.SERVICE_UNAVAILABLE, e.getStatusCode());
  }

  private static byte[] mp4() {
    byte[] datos = new byte[64];
    System.arraycopy(new byte[] {0, 0, 0, 0x20, 'f', 't', 'y', 'p', 'i', 's', 'o', 'm'}, 0, datos, 0, 12);
    return datos;
  }

  @Test void sinBucketElVideoSeGuardaEnDiscoYSeSirve() throws Exception {
    var videos = new VideoService(new AlmacenS3("", "us-east-1", "", "", ""), dir.toString());
    String ref = videos.guardar(new MockMultipartFile("archivo", "clase.mp4", "video/mp4", mp4()));
    assertTrue(ref.matches("/api/v1/videos/[a-f0-9-]{36}\\.mp4"));
    var video = videos.obtener(ref.substring("/api/v1/videos/".length()));
    assertNull(video.redireccion());
    assertEquals("video/mp4", video.tipo());
    assertEquals(64, video.archivo().contentLength());
  }

  @Test void videoLocalRechazaArchivosQueNoSonVideo() throws Exception {
    var videos = new VideoService(new AlmacenS3("", "us-east-1", "", "", ""), dir.toString());
    assertThrows(ResponseStatusException.class,
        () -> videos.guardar(new MockMultipartFile("archivo", "falso.mp4", "video/mp4", "<script>".getBytes())));
    assertThrows(ResponseStatusException.class,
        () -> videos.guardar(new MockMultipartFile("archivo", "clase.exe", "video/mp4", mp4())));
    assertThrows(ResponseStatusException.class, () -> videos.obtener("../secreto.mp4"));
    try (var archivos = Files.list(dir)) { assertEquals(0, archivos.count()); }
  }

  @Test void elVideoDeTempladoVieneIncluido() throws Exception {
    var videos = new VideoService(new AlmacenS3("", "us-east-1", "", "", ""), dir.toString());
    var video = videos.obtener("templado-chocolate.mp4");
    assertTrue(video.archivo().exists());
    assertEquals("video/mp4", video.tipo());
    assertThrows(ResponseStatusException.class, () -> videos.obtener("no-existe.mp4"));
  }
}
