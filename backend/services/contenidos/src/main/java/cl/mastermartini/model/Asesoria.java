package cl.mastermartini.model;

import jakarta.persistence.*;

/** Oferta de asesoría técnica que un cliente puede solicitar. */
@Entity
public class Asesoria {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 120)
  private String titulo;

  @Column(nullable = false, length = 1000)
  private String descripcion;

  /** VIDEOLLAMADA, PRESENCIAL o AMBAS. */
  @Column(nullable = false, length = 12)
  private String modalidad;

  private int duracionMinutos;
  private boolean activa;

  public Long getId() { return id; }
  public String getTitulo() { return titulo; }
  public void setTitulo(String v) { titulo = v; }
  public String getDescripcion() { return descripcion; }
  public void setDescripcion(String v) { descripcion = v; }
  public String getModalidad() { return modalidad; }
  public void setModalidad(String v) { modalidad = v; }
  public int getDuracionMinutos() { return duracionMinutos; }
  public void setDuracionMinutos(int v) { duracionMinutos = v; }
  public boolean isActiva() { return activa; }
  public void setActiva(boolean v) { activa = v; }
}
