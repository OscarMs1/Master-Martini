import { describe, expect, it, vi, beforeEach } from "vitest";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";

const api = vi.fn();
vi.mock("../services/api", () => ({ api: (...args) => api(...args) }));

import { contenidoVacio, urlValida, validarContenido } from "../utils/contenidos";
import FormularioContenido from "../components/admin/FormularioContenido";
import AdminContenidos from "../components/admin/AdminContenidos";

const productos = [
  { id: 3, nombre: "Chocolate 70%" },
  { id: 7, nombre: "Mantequilla" },
];

describe("validación de contenidos", () => {
  it("exige título, categoría, descripción y al menos un paso", () => {
    const e = validarContenido({ ...contenidoVacio, pasos: ["  "] });
    expect(Object.keys(e).sort()).toEqual(["categoria", "descripcion", "pasos", "titulo"]);
  });

  it("acepta URLs https o rutas /api/v1 y rechaza otras", () => {
    expect(urlValida("/api/v1/videos/templado.mp4")).toBe(true);
    expect(urlValida("https://ejemplo.cl/a.png")).toBe(true);
    expect(urlValida("http://ejemplo.cl/a.png")).toBe(false);
    expect(urlValida("javascript:alert(1)")).toBe(false);
    expect(urlValida(`https://e.cl/${"a".repeat(500)}`)).toBe(false);
  });

  it("rechaza un slug con mayúsculas o espacios", () => {
    expect(validarContenido({ ...contenidoVacio, slug: "Mal Slug" }).slug).toBeTruthy();
  });

  it("habla de módulos en un curso", () => {
    expect(validarContenido({ ...contenidoVacio, tipo: "CURSO", pasos: [] }).pasos).toMatch(/módulo/);
  });
});

describe("formulario de contenidos", () => {
  beforeEach(() => api.mockReset());

  it("no envía si hay errores y los muestra junto a cada campo", async () => {
    const guardar = vi.fn();
    render(<FormularioContenido productos={productos} guardar={guardar} cancelar={() => {}} />);
    await userEvent.click(screen.getByRole("button", { name: "Guardar contenido" }));
    expect(guardar).not.toHaveBeenCalled();
    expect(screen.getByLabelText("Título")).toHaveAttribute("aria-invalid", "true");
    expect(screen.getByText("El título debe tener entre 3 y 120 caracteres.")).toBeInTheDocument();
    expect(screen.getByText("Agrega al menos un paso.")).toBeInTheDocument();
  });

  it("llama los pasos «Módulos» cuando el tipo es CURSO", async () => {
    render(<FormularioContenido productos={productos} guardar={() => {}} cancelar={() => {}} />);
    await userEvent.selectOptions(screen.getByLabelText("Tipo"), "CURSO");
    expect(screen.getByRole("group", { name: /módulos/i })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "+ Agregar módulo" })).toBeInTheDocument();
  });

  it("envía el ContenidoRequest limpio con pasos, ingredientes y productos", async () => {
    const guardar = vi.fn();
    render(<FormularioContenido productos={productos} guardar={guardar} cancelar={() => {}} />);
    await userEvent.selectOptions(screen.getByLabelText("Tipo"), "RECETA");
    await userEvent.type(screen.getByLabelText("Título"), "Kuchen de manzana");
    await userEvent.type(screen.getByLabelText("Categoría"), "Pastelería");
    await userEvent.type(screen.getByLabelText("Descripción"), "Un clásico del sur de Chile.");
    await userEvent.type(screen.getByLabelText("Paso 1"), "Preparar la masa");
    await userEvent.click(screen.getByRole("button", { name: "+ Agregar paso" }));
    await userEvent.type(screen.getByLabelText("Paso 2"), "Hornear");
    await userEvent.click(screen.getByRole("button", { name: "Subir paso 2" }));
    await userEvent.click(screen.getByRole("button", { name: "+ Agregar ingrediente" }));
    await userEvent.type(screen.getByLabelText("Ingrediente 1"), "Manzanas");
    await userEvent.click(screen.getByLabelText(/Chocolate 70%/));
    await userEvent.type(screen.getByLabelText("o URL del video"), "https://videos.ejemplo.cl/kuchen.mp4");
    await userEvent.click(screen.getByLabelText(/Publicado/));
    await userEvent.click(screen.getByRole("button", { name: "Guardar contenido" }));
    expect(guardar).toHaveBeenCalledWith({
      tipo: "RECETA",
      titulo: "Kuchen de manzana",
      slug: null,
      categoria: "Pastelería",
      duracion: null,
      dificultad: "FACIL",
      descripcion: "Un clásico del sur de Chile.",
      pasos: ["Hornear", "Preparar la masa"],
      ingredientes: ["Manzanas"],
      productosIds: [3],
      imagenUrl: null,
      videoUrl: "https://videos.ejemplo.cl/kuchen.mp4",
      fuenteUrl: null,
      autor: "Contenido académico",
      nuevo: false,
      publicado: true,
    });
    expect(screen.getByLabelText("Vista previa del video")).toBeInTheDocument();
  });

  it("sube la imagen como multipart «archivo» y muestra la vista previa", async () => {
    api.mockResolvedValue({ url: "/api/v1/imagenes/kuchen.png" });
    render(<FormularioContenido productos={[]} guardar={() => {}} cancelar={() => {}} />);
    const archivo = new File(["x"], "kuchen.png", { type: "image/png" });
    await userEvent.upload(screen.getByLabelText("Imagen del contenido"), archivo);
    expect(api).toHaveBeenCalledWith("/admin/imagenes", expect.objectContaining({ method: "POST" }));
    expect(api.mock.calls[0][1].body.get("archivo")).toBeInstanceOf(File);
    expect(await screen.findByAltText("Vista previa de la imagen del contenido")).toHaveAttribute("src", "/api/v1/imagenes/kuchen.png");
  });

  it("rechaza videos de más de 60 MB sin subirlos", async () => {
    render(<FormularioContenido productos={[]} guardar={() => {}} cancelar={() => {}} />);
    const grande = new File(["x"], "clase.mp4", { type: "video/mp4" });
    Object.defineProperty(grande, "size", { value: 61 * 1024 * 1024 });
    await userEvent.upload(screen.getByLabelText(/Subir video/), grande);
    expect(api).not.toHaveBeenCalled();
    expect(screen.getByRole("alert")).toHaveTextContent("supera los 60 MB");
  });
});

describe("pestaña Aprende", () => {
  beforeEach(() => api.mockReset());
  const lista = [
    { id: 1, slug: "v-templado", tipo: "TECNICA", titulo: "Templado de chocolate", categoria: "Chocolatería", dificultad: "FACIL", descripcion: "Descripción larga", pasos: ["a"], ingredientes: [], productosIds: [], publicado: true, nuevo: true },
    { id: 2, slug: "r-kuchen", tipo: "RECETA", titulo: "Kuchen", categoria: "Pastelería", dificultad: "MEDIO", descripcion: "Descripción larga", pasos: ["a"], ingredientes: [], productosIds: [], publicado: false, nuevo: false },
  ];

  it("filtra por tipo y visibilidad, y despublica con PUT", async () => {
    api.mockImplementation((ruta, opciones) =>
      Promise.resolve(opciones?.method === "PUT" ? { ...lista[0], ...opciones.body, id: 1 } : lista),
    );
    render(<AdminContenidos productos={productos} />);
    expect(await screen.findByText("Templado de chocolate")).toBeInTheDocument();
    await userEvent.selectOptions(screen.getByLabelText("Tipo"), "RECETA");
    expect(screen.queryByText("Templado de chocolate")).toBeNull();
    await userEvent.selectOptions(screen.getByLabelText("Tipo"), "");
    await userEvent.selectOptions(screen.getByLabelText("Visibilidad"), "true");
    expect(screen.queryByText("Kuchen")).toBeNull();
    await userEvent.click(screen.getByRole("button", { name: "Despublicar Templado de chocolate" }));
    await waitFor(() =>
      expect(api).toHaveBeenCalledWith("/admin/contenidos/1", { method: "PUT", body: expect.objectContaining({ publicado: false, slug: "v-templado" }) }),
    );
    expect(await screen.findByRole("status")).toHaveTextContent("quedó como borrador");
  });
});
