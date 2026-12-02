// Reglas del contenido de "Aprende" (técnicas, recetas y cursos), iguales a las del contrato con el backend.

export const TIPOS_CONTENIDO = { TECNICA: "Técnica", RECETA: "Receta", CURSO: "Curso" };
export const DIFICULTADES = { FACIL: "Fácil", MEDIO: "Medio", AVANZADO: "Avanzado" };

export const contenidoVacio = {
  tipo: "TECNICA",
  titulo: "",
  slug: "",
  categoria: "",
  duracion: "",
  dificultad: "FACIL",
  descripcion: "",
  pasos: [""],
  ingredientes: [],
  productosIds: [],
  imagenUrl: "",
  videoUrl: "",
  fuenteUrl: "",
  autor: "Contenido académico",
  nuevo: false,
  publicado: false,
};

const largo = (v) => String(v ?? "").trim().length;

/** URL aceptada: ruta del backend (/api/v1/…) o https completa, hasta 500 caracteres. */
export function urlValida(url) {
  const v = String(url ?? "").trim();
  if (!v) return true;
  if (v.length > 500) return false;
  if (v.startsWith("/api/v1/")) return !/\s/.test(v);
  try {
    return new URL(v).protocol === "https:";
  } catch {
    return false;
  }
}

/** Devuelve { campo: mensaje } con los errores del formulario (vacío si es válido). */
export function validarContenido(d) {
  const e = {};
  const nombrePasos = d.tipo === "CURSO" ? "módulo" : "paso";
  if (!TIPOS_CONTENIDO[d.tipo]) e.tipo = "Elige el tipo de contenido.";
  if (largo(d.titulo) < 3 || largo(d.titulo) > 120) e.titulo = "El título debe tener entre 3 y 120 caracteres.";
  if (d.slug && !/^[a-z0-9]+(?:-[a-z0-9]+)*$/.test(d.slug.trim()))
    e.slug = "Usa solo minúsculas, números y guiones (por ejemplo, templado-chocolate).";
  if (largo(d.categoria) < 2 || largo(d.categoria) > 40) e.categoria = "La categoría debe tener entre 2 y 40 caracteres.";
  if (largo(d.duracion) > 40) e.duracion = "La duración admite hasta 40 caracteres.";
  if (!DIFICULTADES[d.dificultad]) e.dificultad = "Elige la dificultad.";
  if (largo(d.descripcion) < 10 || largo(d.descripcion) > 2000)
    e.descripcion = "La descripción debe tener entre 10 y 2000 caracteres.";
  const pasos = (d.pasos || []).filter((p) => largo(p));
  if (pasos.length < 1) e.pasos = `Agrega al menos un ${nombrePasos}.`;
  else if (pasos.length > 20) e.pasos = `Puedes agregar hasta 20 ${nombrePasos}s.`;
  else if (pasos.some((p) => largo(p) > 600)) e.pasos = `Cada ${nombrePasos} admite hasta 600 caracteres.`;
  const ingredientes = (d.ingredientes || []).filter((p) => largo(p));
  if (ingredientes.length > 40) e.ingredientes = "Puedes agregar hasta 40 ingredientes.";
  else if (ingredientes.some((p) => largo(p) > 200)) e.ingredientes = "Cada ingrediente admite hasta 200 caracteres.";
  for (const campo of ["imagenUrl", "videoUrl", "fuenteUrl"])
    if (!urlValida(d[campo])) e[campo] = "Usa una URL https:// o una ruta /api/v1/… (máx. 500 caracteres).";
  return e;
}

/** Convierte el estado del formulario en el ContenidoRequest del contrato. */
export function aContenidoRequest(d) {
  const texto = (v) => String(v ?? "").trim();
  const opcional = (v) => texto(v) || null;
  return {
    tipo: d.tipo,
    titulo: texto(d.titulo),
    slug: opcional(d.slug),
    categoria: texto(d.categoria),
    duracion: opcional(d.duracion),
    dificultad: d.dificultad,
    descripcion: texto(d.descripcion),
    pasos: (d.pasos || []).map(texto).filter(Boolean),
    ingredientes: (d.ingredientes || []).map(texto).filter(Boolean),
    productosIds: [...(d.productosIds || [])],
    imagenUrl: opcional(d.imagenUrl),
    videoUrl: opcional(d.videoUrl),
    fuenteUrl: opcional(d.fuenteUrl),
    autor: opcional(d.autor),
    nuevo: !!d.nuevo,
    publicado: !!d.publicado,
  };
}

/** Pasa un ContenidoDto del backend al estado del formulario (nulls a cadenas vacías). */
export function desdeContenidoDto(c) {
  const base = { ...contenidoVacio };
  for (const k of Object.keys(base)) if (c[k] !== undefined && c[k] !== null) base[k] = c[k];
  base.pasos = c.pasos?.length ? [...c.pasos] : [""];
  base.ingredientes = [...(c.ingredientes || [])];
  base.productosIds = [...(c.productosIds || [])];
  return base;
}

export const esVideoDirecto = (url) => /^\/api\/v1\/videos\//.test(url || "") || /\.(mp4|webm)(\?.*)?$/i.test(url || "");
