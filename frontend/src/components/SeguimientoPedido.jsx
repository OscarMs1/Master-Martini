import { etapasPedido, etiquetaPedido } from "../utils/estados";

/** Línea de seguimiento simple de un pedido para el cliente. */
export default function SeguimientoPedido({ pedido }) {
  if (pedido.estado === "RECHAZADO")
    return <p className="small text-danger">El pago fue rechazado: este pedido no se preparará.</p>;
  if (!pedido.estadoPedido) return null;
  if (pedido.estadoPedido === "CANCELADO")
    return <p className="small text-danger">Pedido cancelado. Si tienes dudas, escríbenos desde Contacto.</p>;
  const etapas = etapasPedido(pedido);
  const actual = etapas.indexOf(pedido.estadoPedido);
  return (
    <ol className="order-tracking" aria-label={`Seguimiento del pedido: ${etiquetaPedido(pedido.estadoPedido)}`}>
      {etapas.map((e, i) => (
        <li key={e} className={i <= actual ? "hecho" : undefined} aria-current={i === actual ? "step" : undefined}>
          {i < actual ? "✓ " : ""}
          {etiquetaPedido(e)}
        </li>
      ))}
    </ol>
  );
}
