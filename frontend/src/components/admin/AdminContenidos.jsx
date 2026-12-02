import { useEffect, useRef, useState } from "react";
import { api } from "../../services/api";
import { DIFICULTADES, TIPOS_CONTENIDO, aContenidoRequest } from "../../utils/contenidos";
import Estado from "../Estado";
import Aviso from "./Aviso";
import Confirmar from "./Confirmar";
import FormularioContenido from "./FormularioContenido";

/** Pestaña "Aprende": técnicas, recetas y cursos que muestran la app y la web. */
export default function AdminContenidos({ productos = [] }) {
  const [contenidos, setContenidos] = useState([]),
    [loading, setLoading] = useState(true),
    [errorCarga, setErrorCarga] = useState(""),
    [tipo, setTipo] = useState(""),
    [publicado, setPublicado] = useState(""),
    [buscar, setBuscar] = useState(""),
    [editando, setEditando] = useState(undefined),
    [erroresServidor, setErroresServidor] = useState({}),
    [eliminando, setEliminando] = useState(null),
    [busy, setBusy] = useState(false),
    [aviso, setAviso] = useState(null);
  const area = useRef(null);

  async function cargar() {
    setLoading(true);
    setErrorCarga("");
    try {
      setContenidos((await api("/admin/contenidos")) || []);
    } catch (e) {
      setErrorCarga(e.message);
    } finally {
      setLoading(false);
    }
  }
  useEffect(() => {
    cargar();
  }, []);

  function abrir(c) {
    setEditando(c);
    setErroresServidor({});
    setAviso(null);
    requestAnimationFrame(() => area.current?.scrollIntoView?.({ block: "start" }));
  }

  async function guardar(payload) {
    setBusy(true);
    setAviso(null);
    setErroresServidor({});
    try {
      const guardado = editando
        ? await api(`/admin/contenidos/${editando.id}`, { method: "PUT", body: payload })
        : await api("/admin/contenidos", { method: "POST", body: payload });
      setContenidos((lista) =>
        editando ? lista.map((c) => (c.id === editando.id ? guardado : c)) : [guardado, ...lista],
      );
      setEditando(undefined);
      setAviso({ tipo: "ok", texto: `«${guardado?.titulo || payload.titulo}» se guardó correctamente.` });
    } catch (e) {
      setErroresServidor(e.fields || {});
      setAviso({ tipo: "error", texto: e.message });
    } finally {
      setBusy(false);
    }
  }

  async function alternarPublicado(c) {
    setBusy(true);
    setAviso(null);
    try {
      const guardado = await api(`/admin/contenidos/${c.id}`, {
        method: "PUT",
        body: aContenidoRequest({ ...c, publicado: !c.publicado }),
      });
      setContenidos((lista) => lista.map((x) => (x.id === c.id ? guardado : x)));
      setAviso({ tipo: "ok", texto: `«${c.titulo}» ${guardado.publicado ? "ya está publicado" : "quedó como borrador"}.` });
    } catch (e) {
      setAviso({ tipo: "error", texto: e.message });
    } finally {
      setBusy(false);
    }
  }

  async function eliminar() {
    setBusy(true);
    setAviso(null);
    try {
      await api(`/admin/contenidos/${eliminando.id}`, { method: "DELETE" });
      setContenidos((lista) => lista.filter((c) => c.id !== eliminando.id));
      setAviso({ tipo: "ok", texto: `«${eliminando.titulo}» fue eliminado.` });
    } catch (e) {
      setAviso({ tipo: "error", texto: e.message });
    } finally {
      setBusy(false);
      setEliminando(null);
    }
  }

  const texto = buscar.trim().toLowerCase();
  const visibles = contenidos.filter(
    (c) =>
      (!tipo || c.tipo === tipo) &&
      (publicado === "" || String(!!c.publicado) === publicado) &&
      (!texto || `${c.titulo} ${c.categoria} ${c.slug}`.toLowerCase().includes(texto)),
  );

  return (
    <>
      <div className="d-flex gap-3 flex-wrap mb-4 align-items-end">
        <div>
          <label className="form-label" htmlFor="filtro-contenido-tipo">Tipo</label>
          <select id="filtro-contenido-tipo" className="form-select" value={tipo} onChange={(e) => setTipo(e.target.value)}>
            <option value="">Todos</option>
            {Object.entries(TIPOS_CONTENIDO).map(([v, l]) => (
              <option key={v} value={v}>{l}</option>
            ))}
          </select>
        </div>
        <div>
          <label className="form-label" htmlFor="filtro-contenido-publicado">Visibilidad</label>
          <select id="filtro-contenido-publicado" className="form-select" value={publicado} onChange={(e) => setPublicado(e.target.value)}>
            <option value="">Todos</option>
            <option value="true">Publicados</option>
            <option value="false">Borradores</option>
          </select>
        </div>
        <div className="flex-grow-1">
          <label className="form-label" htmlFor="buscar-contenido">Buscar</label>
          <input
            id="buscar-contenido"
            type="search"
            className="form-control admin-search"
            placeholder="Título, categoría o slug"
            value={buscar}
            onChange={(e) => setBuscar(e.target.value)}
          />
        </div>
        <button type="button" className="btn btn-primary" onClick={() => abrir(null)}>
          + Nuevo contenido
        </button>
      </div>
      <Aviso aviso={aviso} onCerrar={() => setAviso(null)} />
      <div ref={area} className="admin-form-area">
        {editando !== undefined && (
          <FormularioContenido
            key={editando?.id || "nuevo"}
            contenido={editando}
            productos={productos}
            guardar={guardar}
            cancelar={() => setEditando(undefined)}
            busy={busy}
            erroresServidor={erroresServidor}
          />
        )}
      </div>
      <Estado loading={loading} error={errorCarga} retry={cargar}>
        {!visibles.length ? (
          <p className="state-box">{contenidos.length ? "Ningún contenido coincide con el filtro." : "Todavía no hay contenidos."}</p>
        ) : (
          <div className="table-responsive">
            <table className="table align-middle">
              <caption>Contenidos de Aprende ({visibles.length})</caption>
              <thead>
                <tr>
                  {["Título", "Tipo", "Dificultad", "Medios", "Estado", "Acciones"].map((t) => (
                    <th scope="col" key={t}>{t}</th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {visibles.map((c) => (
                  <tr key={c.id}>
                    <td>
                      <strong>{c.titulo}</strong>
                      <small className="d-block">
                        {c.categoria} · {c.slug}
                      </small>
                    </td>
                    <td>{TIPOS_CONTENIDO[c.tipo] || c.tipo}</td>
                    <td>{DIFICULTADES[c.dificultad] || c.dificultad}</td>
                    <td>
                      <small>
                        {[c.imagenUrl && "Imagen", c.videoUrl && "Video", c.productosIds?.length && `${c.productosIds.length} prod.`]
                          .filter(Boolean)
                          .join(" · ") || "—"}
                      </small>
                    </td>
                    <td>
                      <span className={`badge ${c.publicado ? "text-bg-success" : "text-bg-secondary"}`}>{c.publicado ? "Publicado" : "Borrador"}</span>
                      {c.nuevo && <span className="badge text-bg-warning ms-1">Nuevo</span>}
                    </td>
                    <td>
                      <div className="d-flex gap-2 flex-wrap">
                        <button type="button" className="btn btn-sm btn-outline-primary" onClick={() => abrir(c)} aria-label={`Editar ${c.titulo}`}>
                          Editar
                        </button>
                        <button
                          type="button"
                          className="btn btn-sm btn-outline-secondary"
                          disabled={busy}
                          onClick={() => alternarPublicado(c)}
                          aria-label={`${c.publicado ? "Despublicar" : "Publicar"} ${c.titulo}`}
                        >
                          {c.publicado ? "Despublicar" : "Publicar"}
                        </button>
                        <button type="button" className="btn btn-sm btn-outline-danger" onClick={() => setEliminando(c)} aria-label={`Eliminar ${c.titulo}`}>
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
      <Confirmar
        abierto={!!eliminando}
        titulo="Eliminar contenido"
        textoConfirmar="Eliminar contenido"
        busy={busy}
        onConfirmar={eliminar}
        onCancelar={() => setEliminando(null)}
      >
        <p>¿Quieres eliminar «{eliminando?.titulo}»? Dejará de verse en la app y la web.</p>
        <p>Si solo quieres ocultarlo, usa «Despublicar».</p>
      </Confirmar>
    </>
  );
}
