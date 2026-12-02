import { useEffect, useState } from "react";
import { api } from "../../services/api";
import { MODALIDADES } from "../../utils/estados";
import Campo from "../Campo";
import Estado from "../Estado";
import Aviso from "./Aviso";
import Confirmar from "./Confirmar";
import BandejaSolicitudes from "./BandejaSolicitudes";

const vacia = { titulo: "", descripcion: "", modalidad: "AMBAS", duracionMinutos: 30, activa: true };

export function validarAsesoria(d) {
  const e = {};
  const t = d.titulo.trim().length,
    desc = d.descripcion.trim().length,
    min = Number(d.duracionMinutos);
  if (t < 3 || t > 120) e.titulo = "El título debe tener entre 3 y 120 caracteres.";
  if (desc < 10 || desc > 1000) e.descripcion = "La descripción debe tener entre 10 y 1000 caracteres.";
  if (!MODALIDADES[d.modalidad]) e.modalidad = "Elige la modalidad.";
  if (!Number.isInteger(min) || min < 15 || min > 240) e.duracionMinutos = "La duración debe estar entre 15 y 240 minutos.";
  return e;
}

function FormularioAsesoria({ asesoria, guardar, cancelar, busy, erroresServidor }) {
  const [data, setData] = useState(asesoria ? { ...vacia, ...asesoria } : vacia);
  const [errores, setErrores] = useState({});
  const err = { ...erroresServidor, ...errores };
  const change = (e) => {
    const { name, type, value, checked } = e.target;
    setData((d) => ({ ...d, [name]: type === "checkbox" ? checked : value }));
  };
  function submit(e) {
    e.preventDefault();
    const encontrados = validarAsesoria(data);
    setErrores(encontrados);
    if (Object.keys(encontrados).length) return;
    guardar({
      titulo: data.titulo.trim(),
      descripcion: data.descripcion.trim(),
      modalidad: data.modalidad,
      duracionMinutos: Number(data.duracionMinutos),
      activa: !!data.activa,
    });
  }
  return (
    <form className="form-panel mb-4" onSubmit={submit} noValidate aria-label={asesoria ? "Editar asesoría" : "Nueva asesoría"}>
      <h2>{asesoria ? "Editar asesoría" : "Nueva asesoría"}</h2>
      <Campo id="campo-asesoria-titulo" name="titulo" label="Título" maxLength={120} value={data.titulo} onChange={change} error={err.titulo} />
      <Campo
        id="campo-asesoria-descripcion"
        name="descripcion"
        label="Descripción"
        as="textarea"
        rows={3}
        maxLength={1000}
        value={data.descripcion}
        onChange={change}
        error={err.descripcion}
      />
      <div className="row">
        <div className="col-md-6">
          <Campo id="campo-asesoria-modalidad" name="modalidad" label="Modalidad" as="select" value={data.modalidad} onChange={change} error={err.modalidad}>
            {Object.entries(MODALIDADES).map(([v, l]) => (
              <option key={v} value={v}>{l}</option>
            ))}
          </Campo>
        </div>
        <div className="col-md-6">
          <Campo
            id="campo-asesoria-duracion"
            name="duracionMinutos"
            label="Duración (minutos)"
            type="number"
            min={15}
            max={240}
            step={5}
            value={data.duracionMinutos}
            onChange={change}
            error={err.duracionMinutos}
          />
        </div>
      </div>
      <label className="choice">
        <input type="checkbox" name="activa" checked={data.activa} onChange={change} /> Activa (se puede solicitar)
      </label>
      <div className="d-flex gap-3 mt-3">
        <button className="btn btn-primary" type="submit" disabled={busy}>
          {busy ? "Guardando…" : "Guardar asesoría"}
        </button>
        <button className="btn btn-outline-primary" type="button" onClick={cancelar}>
          Cancelar
        </button>
      </div>
    </form>
  );
}

/** Pestaña "Asesorías": ofertas (CRUD) y bandeja de solicitudes. */
export default function AdminAsesorias({ onCambio }) {
  const [asesorias, setAsesorias] = useState([]),
    [loading, setLoading] = useState(true),
    [errorCarga, setErrorCarga] = useState(""),
    [editando, setEditando] = useState(undefined),
    [erroresServidor, setErroresServidor] = useState({}),
    [eliminando, setEliminando] = useState(null),
    [busy, setBusy] = useState(false),
    [aviso, setAviso] = useState(null);

  async function cargar() {
    setLoading(true);
    setErrorCarga("");
    try {
      setAsesorias((await api("/admin/asesorias")) || []);
    } catch (e) {
      setErrorCarga(e.message);
    } finally {
      setLoading(false);
    }
  }
  useEffect(() => {
    cargar();
  }, []);

  async function guardar(payload) {
    setBusy(true);
    setAviso(null);
    setErroresServidor({});
    try {
      const guardada = editando
        ? await api(`/admin/asesorias/${editando.id}`, { method: "PUT", body: payload })
        : await api("/admin/asesorias", { method: "POST", body: payload });
      setAsesorias((l) => (editando ? l.map((a) => (a.id === editando.id ? guardada : a)) : [...l, guardada]));
      setEditando(undefined);
      setAviso({ tipo: "ok", texto: `Asesoría «${payload.titulo}» guardada.` });
    } catch (e) {
      setErroresServidor(e.fields || {});
      setAviso({ tipo: "error", texto: e.message });
    } finally {
      setBusy(false);
    }
  }

  async function eliminar() {
    setBusy(true);
    setAviso(null);
    try {
      await api(`/admin/asesorias/${eliminando.id}`, { method: "DELETE" });
      // Si tenía solicitudes el backend solo la desactiva: recargamos para reflejar lo que hizo.
      await cargar();
      setAviso({ tipo: "ok", texto: `Asesoría «${eliminando.titulo}» eliminada (o desactivada si tenía solicitudes).` });
    } catch (e) {
      setAviso({ tipo: "error", texto: e.message });
    } finally {
      setBusy(false);
      setEliminando(null);
    }
  }

  return (
    <>
      <section aria-labelledby="titulo-ofertas" className="mb-5">
        <div className="d-flex justify-content-between gap-3 flex-wrap mb-3">
          <h2 id="titulo-ofertas" className="h4 mb-0">Ofertas de asesoría</h2>
          <button
            type="button"
            className="btn btn-primary"
            onClick={() => {
              setEditando(null);
              setErroresServidor({});
            }}
          >
            + Nueva asesoría
          </button>
        </div>
        <Aviso aviso={aviso} onCerrar={() => setAviso(null)} />
        {editando !== undefined && (
          <FormularioAsesoria
            key={editando?.id || "nueva"}
            asesoria={editando}
            guardar={guardar}
            cancelar={() => setEditando(undefined)}
            busy={busy}
            erroresServidor={erroresServidor}
          />
        )}
        <Estado loading={loading} error={errorCarga} retry={cargar}>
          {!asesorias.length ? (
            <p className="state-box">Todavía no hay asesorías.</p>
          ) : (
            <div className="table-responsive">
              <table className="table align-middle">
                <caption>Asesorías ofrecidas</caption>
                <thead>
                  <tr>
                    {["Título", "Modalidad", "Duración", "Estado", "Acciones"].map((t) => (
                      <th scope="col" key={t}>{t}</th>
                    ))}
                  </tr>
                </thead>
                <tbody>
                  {asesorias.map((a) => (
                    <tr key={a.id}>
                      <td>
                        <strong>{a.titulo}</strong>
                        <small className="d-block">{a.descripcion}</small>
                      </td>
                      <td>{MODALIDADES[a.modalidad] || a.modalidad}</td>
                      <td>{a.duracionMinutos} min</td>
                      <td>
                        <span className={`badge ${a.activa ? "text-bg-success" : "text-bg-secondary"}`}>{a.activa ? "Activa" : "Inactiva"}</span>
                      </td>
                      <td>
                        <div className="d-flex gap-2 flex-wrap">
                          <button type="button" className="btn btn-sm btn-outline-primary" onClick={() => setEditando(a)} aria-label={`Editar ${a.titulo}`}>
                            Editar
                          </button>
                          <button type="button" className="btn btn-sm btn-outline-danger" onClick={() => setEliminando(a)} aria-label={`Eliminar ${a.titulo}`}>
                            Eliminar
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </Estado>
      </section>
      <BandejaSolicitudes onCambio={onCambio} />
      <Confirmar
        abierto={!!eliminando}
        titulo="Eliminar asesoría"
        textoConfirmar="Eliminar asesoría"
        busy={busy}
        onConfirmar={eliminar}
        onCancelar={() => setEliminando(null)}
      >
        <p>¿Quieres eliminar «{eliminando?.titulo}»?</p>
        <p>Si ya tiene solicitudes, se desactivará en lugar de borrarse para conservar el historial.</p>
      </Confirmar>
    </>
  );
}
