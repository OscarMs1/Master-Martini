import { describe, expect, it, vi, beforeEach } from "vitest";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";

const api = vi.fn();
vi.mock("../services/api", () => ({ api: (...args) => api(...args) }));

import { transicionesSolicitud } from "../utils/estados";
import BandejaSolicitudes from "../components/admin/BandejaSolicitudes";
import MisAsesorias from "../components/MisAsesorias";

const solicitud = (id, estado, nombre) => ({
  id,
  asesoriaId: 1,
  asesoriaTitulo: "Asesoría técnica con un chef",
  usuarioId: 5,
  nombre,
  email: `${nombre.split(" ")[0].toLowerCase()}@correo.cl`,
  telefono: "+56912345678",
  fechaPreferida: "2026-12-10",
  horario: "MANANA",
  modalidad: "VIDEOLLAMADA",
  mensaje: "Quiero mejorar mi templado",
  estado,
  notaAdmin: null,
});

describe("transiciones de solicitudes", () => {
  it("sigue PENDIENTE → CONFIRMADA → REALIZADA y permite cancelar antes del final", () => {
    expect(transicionesSolicitud("PENDIENTE")).toEqual(["CONFIRMADA", "CANCELADA"]);
    expect(transicionesSolicitud("CONFIRMADA")).toEqual(["REALIZADA", "CANCELADA"]);
    expect(transicionesSolicitud("REALIZADA")).toEqual([]);
    expect(transicionesSolicitud("CANCELADA")).toEqual([]);
  });
});

describe("bandeja de solicitudes del administrador", () => {
  beforeEach(() => api.mockReset());

  it("carga las pendientes por defecto y vuelve a pedir al cambiar el filtro", async () => {
    api.mockResolvedValueOnce([solicitud(10, "PENDIENTE", "Ana Pérez")]).mockResolvedValueOnce([solicitud(11, "REALIZADA", "Luis Soto")]);
    render(<BandejaSolicitudes />);
    expect(await screen.findByText("Ana Pérez")).toBeInTheDocument();
    expect(api).toHaveBeenCalledWith("/admin/asesorias/solicitudes?estado=PENDIENTE");
    expect(screen.getByRole("button", { name: "Confirmar solicitud de Ana Pérez" })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /Marcar realizada/ })).toBeNull();
    await userEvent.selectOptions(screen.getByLabelText("Estado"), "REALIZADA");
    expect(await screen.findByText("Luis Soto")).toBeInTheDocument();
    expect(api).toHaveBeenLastCalledWith("/admin/asesorias/solicitudes?estado=REALIZADA");
    expect(screen.getByText("Sin acciones")).toBeInTheDocument();
  });

  it("confirma con nota opcional y avisa al panel", async () => {
    const onCambio = vi.fn();
    api
      .mockResolvedValueOnce([solicitud(10, "PENDIENTE", "Ana Pérez")])
      .mockResolvedValueOnce({ ...solicitud(10, "CONFIRMADA", "Ana Pérez"), notaAdmin: "Te llamamos el martes" });
    render(<BandejaSolicitudes onCambio={onCambio} />);
    await userEvent.click(await screen.findByRole("button", { name: "Confirmar solicitud de Ana Pérez" }));
    await userEvent.type(screen.getByLabelText("Nota para el cliente (opcional)"), "Te llamamos el martes");
    await userEvent.click(screen.getByRole("button", { name: "Confirmar" }));
    expect(api).toHaveBeenLastCalledWith("/admin/asesorias/solicitudes/10", {
      method: "PATCH",
      body: { estado: "CONFIRMADA", notaAdmin: "Te llamamos el martes" },
    });
    expect(await screen.findByRole("status")).toHaveTextContent("fue confirmada");
    expect(onCambio).toHaveBeenCalled();
    // Con el filtro "Pendientes" la solicitud confirmada sale de la lista.
    expect(screen.queryByText("Ana Pérez")).toBeNull();
  });

  it("cancela sin nota y muestra el 409 del servidor", async () => {
    api
      .mockResolvedValueOnce([solicitud(10, "PENDIENTE", "Ana Pérez")])
      .mockRejectedValueOnce(Object.assign(new Error("La solicitud ya fue cancelada."), { status: 409 }))
      .mockResolvedValueOnce([]);
    render(<BandejaSolicitudes />);
    await userEvent.click(await screen.findByRole("button", { name: "Cancelar solicitud de Ana Pérez" }));
    await userEvent.click(screen.getByRole("button", { name: "Cancelar solicitud" }));
    expect(api).toHaveBeenCalledWith("/admin/asesorias/solicitudes/10", { method: "PATCH", body: { estado: "CANCELADA" } });
    expect(await screen.findByRole("alert")).toHaveTextContent("La solicitud ya fue cancelada.");
    await waitFor(() => expect(api).toHaveBeenCalledTimes(3));
  });
});

describe("Mis asesorías", () => {
  beforeEach(() => api.mockReset());

  it("lista las solicitudes y permite cancelar solo las pendientes o confirmadas", async () => {
    api
      .mockResolvedValueOnce([solicitud(10, "CONFIRMADA", "Ana Pérez"), { ...solicitud(9, "REALIZADA", "Ana Pérez"), asesoriaTitulo: "Asesoría de vitrina" }])
      .mockResolvedValueOnce(solicitud(10, "CANCELADA", "Ana Pérez"));
    render(<MisAsesorias />);
    expect(await screen.findByText("Asesoría de vitrina")).toBeInTheDocument();
    expect(api).toHaveBeenCalledWith("/asesorias/mis-solicitudes");
    expect(screen.getAllByRole("button", { name: "Cancelar solicitud" })).toHaveLength(1);
    await userEvent.click(screen.getByRole("button", { name: "Cancelar solicitud" }));
    await userEvent.click(screen.getByRole("button", { name: "Sí, cancelar" }));
    expect(api).toHaveBeenLastCalledWith("/asesorias/solicitudes/10/cancelar", { method: "POST" });
    expect(await screen.findByRole("status")).toHaveTextContent("Tu solicitud fue cancelada.");
    expect(screen.queryByRole("button", { name: "Cancelar solicitud" })).toBeNull();
  });
});
