package cl.mastermartini.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

/** Solicitud de un cliente para una asesoría. Relación N:1 con {@link Asesoria}. */
@Entity
public class SolicitudAsesoria {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(optional = false)
  @JoinColumn(name = "asesoria_id", nullable = false)
  private Asesoria asesoria;

  @Column(nullable = false)
  private Long usuarioId;

  @Column(nullable = false, length = 120)
  private String nombre;

  @Column(nullable = false, length = 120)
  private String email;

  @Column(nullable = false, length = 20)
  private String telefono;

  @Column(nullable = false)
  private LocalDate fechaPreferida;

  /** MANANA o TARDE. */
  @Column(nullable = false, length = 10)
  private String horario;

  /** VIDEOLLAMADA o PRESENCIAL. */
  @Column(nullable = false, length = 12)
  private String modalidad;

  @Column(length = 1000)
  private String mensaje;

  /** PENDIENTE, CONFIRMADA, REALIZADA o CANCELADA. */
  @Column(nullable = false, length = 12)
  private String estado;

  @Column(length = 500)
  private String notaAdmin;

  @Column(nullable = false)
  private Instant creado;

  @Column(nullable = false)
  private Instant actualizado;

  public Long getId() { return id; }
  public Asesoria getAsesoria() { return asesoria; }
  public void setAsesoria(Asesoria v) { asesoria = v; }
  public Long getUsuarioId() { return usuarioId; }
  public void setUsuarioId(Long v) { usuarioId = v; }
  public String getNombre() { return nombre; }
  public void setNombre(String v) { nombre = v; }
  public String getEmail() { return email; }
  public void setEmail(String v) { email = v; }
  public String getTelefono() { return telefono; }
  public void setTelefono(String v) { telefono = v; }
  public LocalDate getFechaPreferida() { return fechaPreferida; }
  public void setFechaPreferida(LocalDate v) { fechaPreferida = v; }
  public String getHorario() { return horario; }
  public void setHorario(String v) { horario = v; }
  public String getModalidad() { return modalidad; }
  public void setModalidad(String v) { modalidad = v; }
  public String getMensaje() { return mensaje; }
  public void setMensaje(String v) { mensaje = v; }
  public String getEstado() { return estado; }
  public void setEstado(String v) { estado = v; }
  public String getNotaAdmin() { return notaAdmin; }
  public void setNotaAdmin(String v) { notaAdmin = v; }
  public Instant getCreado() { return creado; }
  public void setCreado(Instant v) { creado = v; }
  public Instant getActualizado() { return actualizado; }
  public void setActualizado(Instant v) { actualizado = v; }
}
