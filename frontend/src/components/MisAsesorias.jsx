import { useEffect, useState } from "react";
import { api } from "../services/api";
import { HORARIOS, MODALIDADES, fechaCorta, solicitudCancelable } from "../utils/estados";
import Insignia from "./Insignia";

/** Sección "Mis asesorías" de Mi cuenta: solicitudes del usuario y opción de cancelarlas. */
export default function MisAsesorias() {
  const [solicitudes, setSolicitudes] = useState([]),
    [loading, setLoading] = useState(true),
    [error, setError] = useState(""),
    [confirmando, setConfirmando] = useState(null),
    [busy, setBusy] = useState(false),
    [aviso, setAviso] = useState(null);

  async function cargar() {
    setLoading(true);
    setError("");
    try {
      setSolicitudes((await api("/asesorias/mis-solicitudes")) || []);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }
  useEffect(() => {
    cargar();
  }, []);

  async function cancelar(s) {
    setBusy(true);
    setAviso(null);
    try {
      const actualizada = await api(`/asesorias/solicitudes/${s.id}/cancelar`, { method: "POST" });
      setSolicitudes((l) => l.map((x) => (x.id === s.id ? actualizada || { ...x, estado: "CANCELADA" } : x)));
      setAviso({ tipo: "ok", texto: "Tu solicitud fue cancelada." });
    } catch (e) {
      setAviso({ tipo: "error", texto: e.message });
      if (e.status === 409) cargar();
    } finally {
      setBusy(false);
      setConfirmando(null);
    }
  }

  return (
    <section className="mt-5" aria-labelledby="titulo-mis-asesorias">
      <h2 id="titulo-mis-asesorias">Mis asesorías</h2>
      {aviso && (
        <p className={`alert ${aviso.tipo === "error" ? "alert-danger" : "alert-success"}`} role={aviso.tipo === "error" ? "alert" : "status"}>
          {aviso.texto}
        </p>
      )}
      {loading ? (
        <p role="status">Cargando tus asesorías…</p>
      ) : error ? (
        <div role="alert">
          <p>No pudimos cargar tus asesorías. {error}</p>
          <button type="button" className="btn btn-sm btn-outline-primary" onClick={cargar}>
            Volver a intentar
          </button>
        </div>
      ) : !solicitudes.length ? (
        <p>Aún no has pedido asesorías. Puedes solicitarlas desde la app Master Martini.</p>
      ) : (
        solicitudes.map((s) => (
          <div className="account-order" key={s.id}>
            <div className="d-flex justify-content-between gap-3 flex-wrap align-items-start">
              <h3 className="h5">{s.asesoriaTitulo}</h3>
              <Insignia tipo="solicitud" estado={s.estado} />
            </div>
            <p className="mb-1">
              {fechaCorta(s.fechaPreferida)} · {HORARIOS[s.horario] || s.horario} · {MODALIDADES[s.modalidad] || s.modalidad}
            </p>
            {s.notaAdmin && <p className="small mb-1">Respuesta del equipo: {s.notaAdmin}</p>}
            {solicitudCancelable(s.estado) &&
              (confirmando === s.id ? (
                <div className="d-flex gap-2 flex-wrap align-items-center mt-2" role="group" aria-label="Confirmar cancelación">
                  <span className="small">¿Cancelar esta solicitud?</span>
                  <button type="button" className="btn btn-sm btn-danger" disabled={busy} onClick={() => cancelar(s)}>
                    {busy ? "Cancelando…" : "Sí, cancelar"}
                  </button>
                  <button type="button" className="btn btn-sm btn-outline-primary" disabled={busy} onClick={() => setConfirmando(null)}>
                    No
                  </button>
                </div>
              ) : (
                <button type="button" className="btn btn-sm btn-outline-danger mt-2" onClick={() => setConfirmando(s.id)}>
                  Cancelar solicitud
                </button>
              ))}
          </div>
        ))
      )}
    </section>
  );
}
