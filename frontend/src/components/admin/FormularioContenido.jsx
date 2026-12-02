import { useState } from "react";
import Campo from "../Campo";
import SubirImagen from "./SubirImagen";
import SubirVideo from "./SubirVideo";
import ListaEditable from "./ListaEditable";
import {
  DIFICULTADES,
  TIPOS_CONTENIDO,
  aContenidoRequest,
  contenidoVacio,
  desdeContenidoDto,
  esVideoDirecto,
  validarContenido,
} from "../../utils/contenidos";

/** Formulario para crear o editar una técnica, receta o curso de "Aprende". */
export default function FormularioContenido({ contenido, productos = [], guardar, cancelar, busy, erroresServidor = {} }) {
  const [data, setData] = useState(() => (contenido ? desdeContenidoDto(contenido) : { ...contenidoVacio, pasos: [""] }));
  const [errores, setErrores] = useState({});
  const [subiendo, setSubiendo] = useState(false);
  const [buscarProducto, setBuscarProducto] = useState("");
  const err = { ...erroresServidor, ...errores };
  const esCurso = data.tipo === "CURSO";

  const set = (campo, valor) => {
    setData((d) => ({ ...d, [campo]: valor }));
    if (errores[campo]) setErrores(({ [campo]: _, ...resto }) => resto);
  };
  const change = (e) => set(e.target.name, e.target.type === "checkbox" ? e.target.checked : e.target.value);

  function submit(e) {
    e.preventDefault();
    const encontrados = validarContenido(data);
    setErrores(encontrados);
    if (Object.keys(encontrados).length) {
      const primero = document.getElementById(`campo-contenido-${Object.keys(encontrados)[0]}`);
      primero?.focus?.();
      return;
    }
    guardar(aContenidoRequest(data));
  }

  function alternarProducto(id) {
    set("productosIds", data.productosIds.includes(id) ? data.productosIds.filter((x) => x !== id) : [...data.productosIds, id]);
  }

  const filtro = buscarProducto.trim().toLowerCase();
  const productosVisibles = productos.filter(
    (p) => data.productosIds.includes(p.id) || !filtro || p.nombre.toLowerCase().includes(filtro),
  );
  const campo = (name, label, props = {}) => (
    <Campo id={`campo-contenido-${name}`} name={name} label={label} value={data[name] ?? ""} onChange={change} error={err[name]} {...props} />
  );

  return (
    <form className="form-panel mb-4" onSubmit={submit} noValidate aria-label={contenido ? "Editar contenido" : "Nuevo contenido"}>
      <h2>{contenido ? "Editar contenido" : "Nuevo contenido"}</h2>
      <div className="row">
        <div className="col-md-4">
          {campo("tipo", "Tipo", {
            as: "select",
            children: Object.entries(TIPOS_CONTENIDO).map(([v, l]) => (
              <option key={v} value={v}>{l}</option>
            )),
          })}
        </div>
        <div className="col-md-8">{campo("titulo", "Título", { required: true, maxLength: 120 })}</div>
      </div>
      <div className="row">
        <div className="col-md-4">{campo("categoria", "Categoría", { required: true, maxLength: 40, placeholder: "Chocolatería" })}</div>
        <div className="col-md-4">{campo("duracion", "Duración", { maxLength: 40, placeholder: "Lectura · 5 min" })}</div>
        <div className="col-md-4">
          {campo("dificultad", "Dificultad", {
            as: "select",
            children: Object.entries(DIFICULTADES).map(([v, l]) => (
              <option key={v} value={v}>{l}</option>
            )),
          })}
        </div>
      </div>
      {campo("descripcion", "Descripción", { as: "textarea", rows: 3, required: true, maxLength: 2000 })}
      <div className="row">
        <div className="col-md-6">
          {campo("slug", "Identificador (slug, opcional)", { maxLength: 120, placeholder: "Se genera desde el título" })}
        </div>
        <div className="col-md-6">{campo("autor", "Autor", { maxLength: 120 })}</div>
      </div>

      <ListaEditable
        id="campo-contenido-pasos"
        titulo={esCurso ? "Módulos" : "Pasos"}
        singular={esCurso ? "Módulo" : "Paso"}
        items={data.pasos}
        onChange={(v) => set("pasos", v)}
        max={20}
        maxLength={600}
        multilinea
        error={err.pasos}
      />
      <ListaEditable
        id="campo-contenido-ingredientes"
        titulo="Ingredientes (opcional)"
        singular="Ingrediente"
        items={data.ingredientes}
        onChange={(v) => set("ingredientes", v)}
        max={40}
        maxLength={200}
        error={err.ingredientes}
      />

      <fieldset className="mb-3">
        <legend className="form-label fs-6">
          Productos relacionados <small className="text-muted">({data.productosIds.length} elegidos)</small>
        </legend>
        {!productos.length ? (
          <p className="small text-muted">No hay productos cargados en el catálogo.</p>
        ) : (
          <>
            <input
              className="form-control form-control-sm mb-2 admin-search"
              type="search"
              aria-label="Filtrar productos relacionados"
              placeholder="Filtrar productos…"
              value={buscarProducto}
              onChange={(e) => setBuscarProducto(e.target.value)}
            />
            <div className="border p-2" style={{ maxHeight: 180, overflowY: "auto" }}>
              {productosVisibles.map((p) => (
                <label className="choice d-block" key={p.id}>
                  <input type="checkbox" checked={data.productosIds.includes(p.id)} onChange={() => alternarProducto(p.id)} /> {p.nombre}
                </label>
              ))}
            </div>
          </>
        )}
      </fieldset>

      <div className="row">
        <div className="col-md-6">
          <SubirImagen
            id="archivo-imagen-contenido"
            label="Imagen del contenido"
            value={null}
            onChange={(url) => set("imagenUrl", url)}
            onBusy={setSubiendo}
          />
          {campo("imagenUrl", "o URL de la imagen", { maxLength: 500, placeholder: "https://… o /api/v1/imagenes/…" })}
          {data.imagenUrl && (
            <div className="mb-3">
              <img src={data.imagenUrl} alt="Vista previa de la imagen del contenido" style={{ width: 220, maxWidth: "100%", height: 150, objectFit: "cover" }} />
              <button type="button" className="btn btn-sm btn-link text-danger" onClick={() => set("imagenUrl", "")}>
                Quitar imagen
              </button>
            </div>
          )}
        </div>
        <div className="col-md-6">
          <SubirVideo id="archivo-video-contenido" onChange={(url) => set("videoUrl", url)} onBusy={setSubiendo} />
          {campo("videoUrl", "o URL del video", { maxLength: 500, placeholder: "https://… o /api/v1/videos/…" })}
          {data.videoUrl && (
            <div className="mb-3">
              {esVideoDirecto(data.videoUrl) ? (
                <video src={data.videoUrl} controls preload="metadata" style={{ width: 260, maxWidth: "100%" }} aria-label="Vista previa del video" />
              ) : (
                <a href={data.videoUrl} target="_blank" rel="noopener noreferrer">
                  Abrir el video en otra pestaña
                </a>
              )}
              <button type="button" className="btn btn-sm btn-link text-danger" onClick={() => set("videoUrl", "")}>
                Quitar video
              </button>
            </div>
          )}
        </div>
      </div>
      {campo("fuenteUrl", "Fuente (URL, opcional)", { maxLength: 500 })}

      <div className="d-flex gap-4 flex-wrap">
        <label className="choice">
          <input type="checkbox" name="publicado" checked={data.publicado} onChange={change} /> Publicado (visible en la app y la web)
        </label>
        <label className="choice">
          <input type="checkbox" name="nuevo" checked={data.nuevo} onChange={change} /> Marcar como nuevo
        </label>
      </div>
      {Object.keys(err).length > 0 && (
        <p className="text-danger small mt-2" role="alert">
          Revisa los campos marcados antes de guardar.
        </p>
      )}
      <div className="d-flex gap-3 mt-3">
        <button className="btn btn-primary" type="submit" disabled={busy || subiendo}>
          {busy ? "Guardando…" : "Guardar contenido"}
        </button>
        <button className="btn btn-outline-primary" type="button" onClick={cancelar}>
          Cancelar
        </button>
      </div>
    </form>
  );
}
