package cl.mastermartini.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Ficha técnica, receta o curso de la sección "Aprende". */
@Entity
public class Contenido {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, unique = true, length = 80)
  private String slug;

  /** TECNICA, RECETA o CURSO. */
  @Column(nullable = false, length = 12)
  private String tipo;

  @Column(nullable = false, length = 120)
  private String titulo;

  @Column(nullable = false, length = 40)
  private String categoria;

  @Column(length = 40)
  private String duracion;

  /** FACIL, MEDIO o AVANZADO. */
  @Column(nullable = false, length = 10)
  private String dificultad;

  @Column(nullable = false, length = 2000)
  private String descripcion;

  /** Pasos de la ficha o receta; en un curso son los módulos. */
  @Convert(converter = ListaJson.Textos.class)
  @Column(columnDefinition = "TEXT")
  private List<String> pasos = new ArrayList<>();

  @Convert(converter = ListaJson.Textos.class)
  @Column(columnDefinition = "TEXT")
  private List<String> ingredientes = new ArrayList<>();

  @Convert(converter = ListaJson.Ids.class)
  @Column(columnDefinition = "TEXT")
  private List<Long> productosIds = new ArrayList<>();

  /**
   * Palabras clave (separadas por "|") de productos del seed que aún no se relacionan con ids reales
   * del catálogo. Null cuando ya se resolvieron o cuando un administrador editó el contenido.
   */
  @Column(length = 500)
  private String productosPendientes;

  @Column(length = 500)
  private String imagenUrl;

  @Column(length = 500)
  private String videoUrl;

  @Column(length = 500)
  private String fuenteUrl;

  @Column(length = 80)
  private String autor;

  private boolean nuevo;
  private boolean publicado;

  @Column(nullable = false)
  private Instant creado;

  @Column(nullable = false)
  private Instant actualizado;

  public Long getId() { return id; }
  public String getSlug() { return slug; }
  public void setSlug(String v) { slug = v; }
  public String getTipo() { return tipo; }
  public void setTipo(String v) { tipo = v; }
  public String getTitulo() { return titulo; }
  public void setTitulo(String v) { titulo = v; }
  public String getCategoria() { return categoria; }
  public void setCategoria(String v) { categoria = v; }
  public String getDuracion() { return duracion; }
  public void setDuracion(String v) { duracion = v; }
  public String getDificultad() { return dificultad; }
  public void setDificultad(String v) { dificultad = v; }
  public String getDescripcion() { return descripcion; }
  public void setDescripcion(String v) { descripcion = v; }
  public List<String> getPasos() { return pasos; }
  public void setPasos(List<String> v) { pasos = v == null ? new ArrayList<>() : new ArrayList<>(v); }
  public List<String> getIngredientes() { return ingredientes; }
  public void setIngredientes(List<String> v) { ingredientes = v == null ? new ArrayList<>() : new ArrayList<>(v); }
  public List<Long> getProductosIds() { return productosIds; }
  public void setProductosIds(List<Long> v) { productosIds = v == null ? new ArrayList<>() : new ArrayList<>(v); }
  public String getProductosPendientes() { return productosPendientes; }
  public void setProductosPendientes(String v) { productosPendientes = v; }
  public String getImagenUrl() { return imagenUrl; }
  public void setImagenUrl(String v) { imagenUrl = v; }
  public String getVideoUrl() { return videoUrl; }
  public void setVideoUrl(String v) { videoUrl = v; }
  public String getFuenteUrl() { return fuenteUrl; }
  public void setFuenteUrl(String v) { fuenteUrl = v; }
  public String getAutor() { return autor; }
  public void setAutor(String v) { autor = v; }
  public boolean isNuevo() { return nuevo; }
  public void setNuevo(boolean v) { nuevo = v; }
  public boolean isPublicado() { return publicado; }
  public void setPublicado(boolean v) { publicado = v; }
  public Instant getCreado() { return creado; }
  public void setCreado(Instant v) { creado = v; }
  public Instant getActualizado() { return actualizado; }
  public void setActualizado(Instant v) { actualizado = v; }
}
