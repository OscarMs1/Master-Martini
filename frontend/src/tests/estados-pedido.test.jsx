import { describe, expect, it, vi, beforeEach } from "vitest";
import { render, screen, within, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";

const api = vi.fn();
vi.mock("../services/api", () => ({ api: (...args) => api(...args) }));

import { transicionesPedido } from "../utils/estados";
import PedidosAdmin from "../components/admin/PedidosAdmin";
import SeguimientoPedido from "../components/SeguimientoPedido";

const domicilio = (estadoPedido) => ({ id: 1, estado: "APROBADO", entrega: "domicilio", estadoPedido });
const retiro = (estadoPedido) => ({ id: 2, estado: "APROBADO", entrega: "retiro", estadoPedido });

describe("transiciones ofrecidas según el estado del pedido", () => {
  it("con despacho a domicilio ofrece EN_CAMINO y nunca LISTO_PARA_RETIRO", () => {
    expect(transicionesPedido(domicilio("RECIBIDO"))).toEqual(["EN_PREPARACION", "EN_CAMINO", "ENTREGADO", "CANCELADO"]);
    expect(transicionesPedido(domicilio("EN_PREPARACION"))).toEqual(["EN_CAMINO", "ENTREGADO", "CANCELADO"]);
    expect(transicionesPedido(domicilio("EN_CAMINO"))).toEqual(["ENTREGADO", "CANCELADO"]);
  });

  it("con retiro ofrece LISTO_PARA_RETIRO y nunca EN_CAMINO", () => {
    expect(transicionesPedido(retiro("RECIBIDO"))).toEqual(["EN_PREPARACION", "LISTO_PARA_RETIRO", "ENTREGADO", "CANCELADO"]);
    expect(transicionesPedido(retiro("LISTO_PARA_RETIRO"))).toEqual(["ENTREGADO", "CANCELADO"]);
  });

  it("no ofrece nada para estados finales ni pagos rechazados", () => {
    expect(transicionesPedido(domicilio("ENTREGADO"))).toEqual([]);
    expect(transicionesPedido(retiro("CANCELADO"))).toEqual([]);
    expect(transicionesPedido({ id: 3, estado: "RECHAZADO", entrega: "domicilio", estadoPedido: null })).toEqual([]);
  });
});

const pedidos = [
  { id: 11, nombre: "Ana Pérez", email: "ana@correo.cl", estado: "APROBADO", estadoPedido: "RECIBIDO", entrega: "retiro", total: 10000, lineas: [], direccion: "Tienda", comuna: "Santiago" },
  { id: 12, nombre: "Luis Soto", email: "luis@correo.cl", estado: "APROBADO", estadoPedido: "ENTREGADO", entrega: "domicilio", total: 5000, lineas: [], direccion: "Calle 1", comuna: "Ñuñoa" },
  { id: 13, nombre: "Eva Díaz", email: "eva@correo.cl", estado: "RECHAZADO", estadoPedido: null, entrega: "domicilio", total: 7000, lineas: [], direccion: "Calle 2", comuna: "Maipú" },
];

describe("pestaña Pedidos del administrador", () => {
  beforeEach(() => api.mockReset());

  it("muestra insignias, solo las transiciones válidas y nada para finales o rechazados", () => {
    render(<PedidosAdmin pedidos={pedidos} onActualizado={() => {}} />);
    const select = screen.getByLabelText("Nuevo estado del pedido #11");
    const opciones = within(select).getAllByRole("option").map((o) => o.value);
    expect(opciones).toEqual(["", "EN_PREPARACION", "LISTO_PARA_RETIRO", "ENTREGADO", "CANCELADO"]);
    expect(screen.queryByLabelText("Nuevo estado del pedido #12")).toBeNull();
    expect(screen.queryByLabelText("Nuevo estado del pedido #13")).toBeNull();
    expect(screen.getByText("Estado final")).toBeInTheDocument();
    expect(screen.getByText("Pago rechazado: no se gestiona")).toBeInTheDocument();
    expect(screen.getByText("Recibido", { selector: ".badge" })).toBeInTheDocument();
  });

  it("filtra por estado y busca por cliente o número", async () => {
    render(<PedidosAdmin pedidos={pedidos} onActualizado={() => {}} />);
    await userEvent.selectOptions(screen.getByLabelText("Estado"), "ENTREGADO");
    expect(screen.getByText("Luis Soto")).toBeInTheDocument();
    expect(screen.queryByText("Ana Pérez")).toBeNull();
    await userEvent.selectOptions(screen.getByLabelText("Estado"), "");
    await userEvent.type(screen.getByLabelText("Buscar por cliente o número"), "#13");
    expect(screen.getByText("Eva Díaz")).toBeInTheDocument();
    expect(screen.queryByText("Luis Soto")).toBeNull();
  });

  it("envía el PATCH con el nuevo estado y avisa el resultado", async () => {
    const onActualizado = vi.fn();
    api.mockResolvedValue({ ...pedidos[0], estadoPedido: "EN_PREPARACION" });
    render(<PedidosAdmin pedidos={pedidos} onActualizado={onActualizado} />);
    await userEvent.selectOptions(screen.getByLabelText("Nuevo estado del pedido #11"), "EN_PREPARACION");
    await userEvent.click(screen.getByRole("button", { name: "Aplicar estado al pedido #11" }));
    expect(api).toHaveBeenCalledWith("/admin/pedidos/11/estado", { method: "PATCH", body: { estado: "EN_PREPARACION" } });
    expect(await screen.findByRole("status")).toHaveTextContent("ahora está «En preparación»");
    expect(onActualizado).toHaveBeenCalledWith(expect.objectContaining({ id: 11, estadoPedido: "EN_PREPARACION" }));
  });

  it("pide confirmación antes de cancelar", async () => {
    api.mockResolvedValue({ ...pedidos[0], estadoPedido: "CANCELADO" });
    render(<PedidosAdmin pedidos={pedidos} onActualizado={() => {}} />);
    await userEvent.selectOptions(screen.getByLabelText("Nuevo estado del pedido #11"), "CANCELADO");
    await userEvent.click(screen.getByRole("button", { name: "Aplicar estado al pedido #11" }));
    expect(api).not.toHaveBeenCalled();
    expect(screen.getByText(/quieres cancelar el pedido #11/i)).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Sí, cancelar pedido" }));
    expect(api).toHaveBeenCalledWith("/admin/pedidos/11/estado", { method: "PATCH", body: { estado: "CANCELADO" } });
  });

  it("muestra el 409 del servidor y recarga la lista", async () => {
    const recargar = vi.fn();
    api.mockRejectedValueOnce(Object.assign(new Error("El pedido ya fue entregado."), { status: 409 }));
    render(<PedidosAdmin pedidos={pedidos} onActualizado={() => {}} recargar={recargar} />);
    await userEvent.selectOptions(screen.getByLabelText("Nuevo estado del pedido #11"), "ENTREGADO");
    await userEvent.click(screen.getByRole("button", { name: "Aplicar estado al pedido #11" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("El pedido ya fue entregado.");
    await waitFor(() => expect(recargar).toHaveBeenCalled());
  });
});

describe("seguimiento del pedido en Mi cuenta", () => {
  it("marca la etapa actual según el tipo de entrega", () => {
    render(<SeguimientoPedido pedido={{ estado: "APROBADO", entrega: "retiro", estadoPedido: "EN_PREPARACION" }} />);
    const lista = screen.getByRole("list", { name: /en preparación/i });
    expect(within(lista).getAllByRole("listitem").map((li) => li.textContent)).toEqual([
      "✓ Recibido",
      "En preparación",
      "Listo para retiro",
      "Entregado",
    ]);
    expect(within(lista).getByText("En preparación")).toHaveAttribute("aria-current", "step");
  });

  it("avisa si el pago fue rechazado", () => {
    render(<SeguimientoPedido pedido={{ estado: "RECHAZADO", entrega: "domicilio", estadoPedido: null }} />);
    expect(screen.getByText(/pago fue rechazado/i)).toBeInTheDocument();
  });
});
