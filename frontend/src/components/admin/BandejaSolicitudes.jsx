import { useEffect, useState } from "react";
import { api } from "../../services/api";
import { ESTADOS_SOLICITUD, HORARIOS, MODALIDADES, fechaCorta, transicionesSolicitud } from "../../utils/estados";
import Estado from "../Estado";
import Insignia from "../Insignia";
import Aviso from "./Aviso";
import Confirmar from "./Confirmar";

const ACCIONES = {
  CONFIRMADA: { boton: "Confirmar", titulo: "Confirmar solicitud", hecho: "confirmada", peligro: false },
  REALIZADA: { boton: "Marcar realizada", titulo: "Marcar como realizada", hecho: "marcada como realizada", peligro: false },
  CANCELADA: { boton: "Cancelar", titulo: "Cancelar solicitud", hecho: "cancelada", peligro: true },
};

/** Bandeja de solicitudes de asesoría con filtro por estado y cambio de estado con nota opcional. */
export default function BandejaSolicitudes({ onCambio }) {
  const [solicitudes, setSolicitudes] = useState([]),
    [estado, setEstado] = useState("PENDIENTE"),
    [loading, setLoading] = useState(true),
    [errorCarga, setErrorCarga] = useState(""),
    [accion, setAccion] = useState(null),
    [nota, setNota] = useState(""),
    [busy, setBusy] = useState(false),
    [aviso, setAviso] = useState(null);

  async function cargar(filtro = estado) {
    setLoading(true);
    setErrorCarga("");
    try {
      const query = filtro ? `?estado=${encodeURIComponent(filtro)}` : "";
      setSolicitudes((await api(`/admin/asesorias/solicitudes${query}`)) || []);
    } catch (e) {
      setErrorCarga(e.message);
    } finally {
      setLoading(false);
    }
  }
  useEffect(() => {
    cargar(estado);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [estado]);

  function abrir(solicitud, destino) {
    setAccion({ solicitud, destino });
    setNota(solicitud.notaAdmin || "");
  }

  async function aplicar() {
    const { solicitud, destino } = accion;
    setBusy(true);
    setAviso(null);
    try {
      const body = { estado: destino, ...(nota.trim() && { notaAdmin: nota.trim() }) };
      const actualizada = await api(`/admin/asesorias/solicitudes/${solicitud.id}`, { method: "PATCH", body });
      setSolicitudes((lista) =>
        lista
          .map((s) => (s.id === solicitud.id ? actualizada || { ...s, estado: destino } : s))
          .filter((s) => !estado || s.estado === estado),
      );
      setAviso({ tipo: "ok", texto: `La solicitud de ${solicitud.nombre} fue ${ACCIONES[destino].hecho}.` });
      onCambio?.();
    } catch (e) {
      setAviso({
        tipo: "error",
        texto: e.status === 409 ? `${e.message || "La solicitud ya no admite ese cambio."} Actualizamos la bandeja.` : e.message,
      });
      if (e.status === 409) cargar();
    } finally {
      setBusy(false);
      setAccion(null);
    }
  }

  const info = accion && ACCIONES[accion.destino];
  return (
    <section aria-labelledby="titulo-bandeja">
      <div className="d-flex gap-3 flex-wrap align-items-end mb-3">
        <h2 id="titulo-bandeja" className="h4 me-auto mb-0">Solicitudes</h2>
        <div>
          <label className="form-label" htmlFor="filtro-solicitudes">Estado</label>
          <select id="filtro-solicitudes" className="form-select" value={estado} onChange={(e) => setEstado(e.target.value)}>
            <option value="">Todas</option>
            {Object.entries(ESTADOS_SOLICITUD).map(([v, { etiqueta }]) => (
              <option key={v} value={v}>{etiqueta}</option>
            ))}
          </select>
        </div>
        <button type="button" className="btn btn-outline-primary" onClick={() => cargar()}>
          Actualizar
        </button>
      </div>
      <Aviso aviso={aviso} onCerrar={() => setAviso(null)} />
      <Estado loading={loading} error={errorCarga} retry={() => cargar()}>
        {!solicitudes.length ? (
          <p className="state-box">No hay solicitudes {estado ? `en estado «${ESTADOS_SOLICITUD[estado].etiqueta.toLowerCase()}»` : "todavía"}.</p>
        ) : (
          <div className="table-responsive">
            <table className="table align-middle">
              <caption>Solicitudes de asesoría ({solicitudes.length})</caption>
              <thead>
                <tr>
                  {["Cliente", "Asesoría", "Preferencia", "Mensaje", "Estado", "Acciones"].map((t) => (
                    <th scope="col" key={t}>{t}</th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {solicitudes.map((s) => (
                  <tr key={s.id}>
                    <td>
                      {s.nombre}
                      <small className="d-block">{s.email}</small>
                      <small className="d-block">{s.telefono}</small>
                    </td>
                    <td>{s.asesoriaTitulo}</td>
                    <td>
                      {fechaCorta(s.fechaPreferida)}
                      <small className="d-block">
                        {HORARIOS[s.horario] || s.horario} · {MODALIDADES[s.modalidad] || s.modalidad}
                      </small>
                    </td>
                    <td>
                      <p className="mb-0">{s.mensaje || "—"}</p>
                      {s.notaAdmin && <small className="d-block">Nota: {s.notaAdmin}</small>}
                    </td>
                    <td>
                      <Insignia tipo="solicitud" estado={s.estado} />
                    </td>
                    <td>
                      <div className="d-flex gap-2 flex-wrap">
                        {transicionesSolicitud(s.estado).map((destino) => (
                          <button
                            key={destino}
                            type="button"
                            className={`btn btn-sm ${destino === "CANCELADA" ? "btn-outline-danger" : "btn-outline-primary"}`}
                            onClick={() => abrir(s, destino)}
                            aria-label={`${ACCIONES[destino].boton} solicitud de ${s.nombre}`}
                          >
                            {ACCIONES[destino].boton}
                          </button>
                        ))}
                        {!transicionesSolicitud(s.estado).length && <small>Sin acciones</small>}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Estado>
      <Confirmar
        abierto={!!accion}
        titulo={info?.titulo}
        textoConfirmar={info?.boton === "Cancelar" ? "Cancelar solicitud" : info?.boton}
        peligro={info?.peligro}
        busy={busy}
        onConfirmar={aplicar}
        onCancelar={() => setAccion(null)}
      >
        <p>
          {accion?.solicitud.nombre} · {accion?.solicitud.asesoriaTitulo}
        </p>
        <label className="form-label" htmlFor="nota-solicitud">Nota para el cliente (opcional)</label>
        <textarea
          id="nota-solicitud"
          className="form-control mb-3"
          rows={3}
          maxLength={500}
          value={nota}
          onChange={(e) => setNota(e.target.value)}
          placeholder="Por ejemplo: te llamamos el martes a las 10:00"
        />
      </Confirmar>
    </section>
  );
}
