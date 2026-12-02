# API: Swagger y autenticación JWT

## Swagger UI

Con el proyecto levantado, abre:

- Local: http://localhost:8095/swagger-ui.html
- AWS: `https://dxxxx.cloudfront.net/swagger-ui.html`

Arriba a la derecha, en **"Select a definition"**, eliges el servicio: `auth-usuarios`, `catalogo`,
`pedidos`, `clases-contacto` o `contenidos`. Todas las rutas se llaman a través del gateway.

Para probar rutas que exigen cuenta:

1. Ejecuta `POST /api/v1/auth/token` (en `auth-usuarios`) con tu correo y contraseña.
2. Copia el `accessToken` de la respuesta.
3. Pulsa **Authorize** (el candado) y pega el token.

Para apagar Swagger, define `SWAGGER_ENABLED=false` en `.env`.

## Versionado

Todas las rutas de la API llevan la versión: `/api/v1/...`. Por ejemplo, `GET /api/v1/productos` o
`POST /api/v1/auth/login`. Si en el futuro cambia el formato de alguna respuesta, se publica
`/api/v2/...` y `/api/v1` sigue funcionando para las apps que ya están instaladas.

- Las imágenes y videos subidos antes del versionado quedaron guardados como `/api/imagenes/...` y
  `/api/videos/...`. Esas rutas siguen respondiendo, igual que las nuevas `/api/v1/imagenes/...`.
- En el frontend, la versión está definida en un solo lugar: la constante `API` de `src/services/api.js`.

## Modelo de datos

Cada microservicio tiene su propia base de datos MySQL. Dentro de cada base, las relaciones son
llaves foráneas reales mapeadas con JPA:

| Servicio | Entidad | Relación |
|---|---|---|
| catalogo | `Favorito` | N:1 con `Producto` (`@ManyToOne`, FK `favorito.producto_id`) |
| catalogo | `Resena` | N:1 con `Producto` (`@ManyToOne`, FK `resena.producto_id`) |
| clases-contacto | `Inscripcion` | N:1 con `Clase` (`@ManyToOne`, FK `inscripcion.clase_id`) |
| pedidos | `Pedido` | 1:N con sus líneas (`@ElementCollection`, tabla `pedido_lineas`) |
| contenidos | `SolicitudAsesoria` | N:1 con `Asesoria` (`@ManyToOne`, FK `solicitud_asesoria.asesoria_id`) |
| auth-usuarios | `RefreshToken` | N:1 con el usuario (por email) |

Las referencias **entre microservicios**, como `usuarioId` en un pedido o `productoId` en una línea,
se guardan solo como ID. No hay llave foránea porque cada servicio tiene su propia base de datos
(*database per service*). La validez de esos IDs la comprueba el servicio dueño a través de la API.
Por ejemplo, pedidos consulta a catálogo el precio y el stock.

## Cómo funciona la autenticación

El proyecto no usa sesiones en el servidor. Cada petición se autentica con
`Authorization: Bearer <accessToken>`.

| | Página web | App del teléfono |
|---|---|---|
| Login | `POST /api/v1/auth/login` | `POST /api/v1/auth/token` |
| Access token (15 min) | En el cuerpo. La página lo guarda **solo en memoria** | En el cuerpo |
| Token de renovación (7 días) | Cookie `mm_refresh` HttpOnly que JavaScript no puede leer | En el cuerpo (`refreshToken`) |
| Renovar | `POST /api/v1/auth/refresh` (la cookie va sola) | `POST /api/v1/auth/refresh` con `{"refreshToken": "..."}` |
| Cerrar sesión | `POST /api/v1/auth/logout` | `POST /api/v1/auth/logout` con `{"refreshToken": "..."}` |

### Medidas de seguridad

- **Access token corto y solo en memoria (web):**
  - Dura 15 minutos (`JWT_MINUTOS`).
  - Nunca se guarda en `localStorage` ni en `sessionStorage`.
  - Al recargar la página, la sesión se recupera con la cookie de renovación.
- **Cookie de renovación protegida:**
  - Es `HttpOnly`, así que JavaScript no puede leerla y un script inyectado no puede robarla.
  - Es `SameSite=Strict`, así que otro sitio no puede usarla.
  - Solo viaja a `/api/v1/auth`.
  - En AWS es `Secure` (`COOKIE_SECURE=true`) y solo viaja por HTTPS.
- **Protección CSRF:**
  - Las rutas que usan la cookie (`login`, `refresh` y `logout` de la web) solo aceptan peticiones con un `Origin` incluido en `FRONTEND_ORIGIN`.
  - El resto de la API exige la cabecera `Authorization`, que el navegador nunca agrega solo, así que otro sitio no puede falsificar esas peticiones.
- **Rotación con detección de robo:**
  - Cada renovación entrega un token nuevo y deja gastado el anterior.
  - Si alguien vuelve a usar un token gastado, se asume robo y se cierran todas las sesiones que salieron de ese login.
  - Hay un margen de 30 segundos para que dos pestañas puedan renovar a la vez.
- **Tokens guardados como hash:** la base de datos solo guarda el hash SHA-256 de los tokens de renovación, nunca el token.
- **Revocación inmediata:**
  - Cambiar la contraseña invalida todos los tokens del usuario, tanto los de acceso como los de renovación.
  - El rol se lee siempre de la base de datos. Si alguien deja de ser admin, pierde el acceso al instante.
  - Una cuenta borrada no puede entrar.
- **Cabeceras de seguridad (nginx):**
  - Una CSP estricta: solo se ejecutan scripts del propio sitio.
  - `X-Frame-Options`, `nosniff` y `Referrer-Policy`.
  - Ver `frontend/nginx-seguridad.conf`.
- **Pestañas sincronizadas:** al cerrar sesión en una pestaña, las demás también la cierran.

### App móvil

```http
POST /api/v1/auth/token
Content-Type: application/json

{"email": "cliente@correo.cl", "password": "..."}
```

```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "refreshToken": "q3J0...",
  "usuario": {"id": 1, "nombre": "...", "email": "...", "rol": "CLIENTE"}
}
```

- Envía `Authorization: Bearer <accessToken>` en cada petición.
- Cuando la API responda `401`:
  1. Llama a `POST /api/v1/auth/refresh` con `{"refreshToken": "..."}`.
  2. Guarda el **nuevo** `refreshToken`, porque el anterior ya no sirve.
  3. Repite la petición.
- Si la renovación también responde `401`, la app debe pedir login otra vez.
- Guarda el `refreshToken` en almacenamiento seguro: Keychain en iOS, o EncryptedSharedPreferences o
  DataStore cifrado en Android.

### Variables de `.env`

| Variable | Para qué |
|---|---|
| `JWT_SECRET` | Firma los tokens. Al menos 32 caracteres; genera uno con `openssl rand -hex 32`. Si lo cambias, todos deben volver a iniciar sesión. |
| `JWT_MINUTOS` | Duración del access token (15 por defecto). |
| `REFRESH_DIAS` | Cuántos días se recuerda la sesión sin volver a escribir la contraseña (7 por defecto). |
| `COOKIE_SECURE` | `true` en AWS (HTTPS). `false` solo en local con http. |
| `FRONTEND_ORIGIN` | Dominios desde los que la web puede iniciar sesión, separados por comas. |

## Preguntas del asistente de ayuda (administrador)

Cada pregunta que se le hace al asistente (`POST /api/v1/asistente`) se guarda para que el
administrador vea qué se consulta más. Está en el panel de administración, pestaña **Chatbot**.

- **Qué se guarda:** solo el texto de la pregunta (máximo 300 caracteres) y la fecha. No se guarda la
  IP ni el usuario, porque los visitantes pueden escribir datos personales en el chat.
- **Cuánto tiempo:** se borran solas a los 90 días (`ConsultaAsistenteService.RETENCION`).
- **Qué se registra:** las preguntas que el asistente respondió y las que no pudo responder por un
  fallo propio (por ejemplo, sin saldo en la cuenta de Anthropic). No se registran las rechazadas por
  exceso de preguntas (429) ni por datos inválidos (400).
- **Agrupación:** las preguntas repetidas se cuentan juntas ignorando mayúsculas, tildes y signos:
  "¿Qué ofertas hay?" y "que ofertas hay" son la misma.

`GET /api/v1/admin/asistente/consultas` (solo `ADMINISTRADOR`) devuelve:

```json
{
  "total": 120,
  "hoy": 8,
  "retencionDias": 90,
  "porDia": [{"fecha": "2026-11-26", "total": 8}],
  "masFrecuentes": [{"pregunta": "¿Qué ofertas hay?", "veces": 14}],
  "recientes": [{"texto": "hola", "fecha": "2026-11-26T15:00:00Z", "respondida": true}]
}
```

`porDia` trae los últimos 14 días (hora de Chile), `masFrecuentes` las 20 preguntas más repetidas y
`recientes` las últimas 50. La tabla `consulta_asistente` vive en la base de `clases-contacto` y se
crea sola al arrancar.

## Contenidos de "Aprende" (servicio `contenidos`)

Fichas técnicas, recetas y cursos que antes estaban fijos en la app Android. Se cargan al iniciar
(seed idempotente: solo si la tabla está vacía) y conservan como `slug` los ids de la app
(`v-templado`, `r-kuchen`, `c-chocolate`, `c-hoja`, `c-vitrina`…).

| Método y ruta | Quién | Descripción |
|---|---|---|
| `GET /api/v1/contenidos?tipo=TECNICA` | público | Solo publicados. `tipo` opcional (`TECNICA`, `RECETA`, `CURSO`). Primero los `nuevo` y luego por `actualizado` desc |
| `GET /api/v1/contenidos/{idOSlug}` | público | Id numérico o slug. 404 si no existe o no está publicado |
| `GET /api/v1/admin/contenidos` | admin | Todos, incluidos los no publicados |
| `POST /api/v1/admin/contenidos` | admin | `ContenidoRequest` → 201 + `ContenidoDto` |
| `PUT /api/v1/admin/contenidos/{id}` | admin | `ContenidoRequest` → `ContenidoDto` |
| `DELETE /api/v1/admin/contenidos/{id}` | admin | 204 |

```json
{
  "id": 1, "slug": "v-templado", "tipo": "TECNICA",
  "titulo": "Templado de chocolate paso a paso", "categoria": "Chocolatería",
  "duracion": "Lectura · 5 min", "dificultad": "FACIL", "descripcion": "…",
  "pasos": ["…"], "ingredientes": [], "productosIds": [3],
  "imagenUrl": null, "videoUrl": "/api/v1/videos/templado-chocolate.mp4", "fuenteUrl": null,
  "autor": "Contenido académico", "nuevo": true, "publicado": true,
  "creado": "2026-12-01T12:00:00Z", "actualizado": "2026-12-01T12:00:00Z"
}
```

- En un `CURSO`, `pasos` son los módulos. `dificultad`: `FACIL`, `MEDIO`, `AVANZADO`.
- `ContenidoRequest` tiene los mismos campos salvo `id`, `creado` y `actualizado` (si se reenvían, se
  ignoran). Validaciones: `titulo` 3–120, `categoria` 2–40, `descripcion` 10–2000, `duracion` ≤ 40,
  `pasos` 1–20 ítems de ≤ 600, `ingredientes` ≤ 40 ítems de ≤ 200, URLs ≤ 500 (`/api/v1/…` o `https://…`).
  Sin `slug` se genera desde el título (sin tildes; con sufijo `-2`, `-3`… si ya existe). Un `slug`
  repetido responde 409. `publicado` vale `true` y `nuevo` `false` si no se envían.
- `productosIds` del seed se resuelven contra el catálogo buscando palabras clave en el nombre del
  producto (por ejemplo "cobertura" → "Cobertura de chocolate"). Si una palabra no coincide con ningún
  producto (manteca de cacao, brillo) se omite. Si el administrador edita el contenido, manda su lista.
- Las imágenes se suben con `POST /api/v1/admin/imagenes` (catálogo) y se guarda la `url` devuelta.

## Asesorías (servicio `contenidos`)

| Método y ruta | Quién | Descripción |
|---|---|---|
| `GET /api/v1/asesorias` | público | Solo activas |
| `POST /api/v1/asesorias/{id}/solicitudes` | cliente | `{fechaPreferida, horario, modalidad, telefono, mensaje}` → 201 + `SolicitudDto` |
| `GET /api/v1/asesorias/mis-solicitudes` | cliente | Las propias, más recientes primero |
| `POST /api/v1/asesorias/solicitudes/{id}/cancelar` | dueño | Solo desde `PENDIENTE` o `CONFIRMADA` |
| `GET /api/v1/admin/asesorias` | admin | Activas e inactivas |
| `POST`, `PUT /{id}`, `DELETE /{id}` en `/api/v1/admin/asesorias` | admin | CRUD. Con solicitudes, `DELETE` la desactiva (`activa=false`) |
| `GET /api/v1/admin/asesorias/solicitudes?estado=PENDIENTE` | admin | `estado` opcional |
| `PATCH /api/v1/admin/asesorias/solicitudes/{id}` | admin | `{"estado": "CONFIRMADA", "notaAdmin": "…"}` |

- `AsesoriaDto`: `{id, titulo, descripcion, modalidad, duracionMinutos, activa}`; `modalidad`:
  `VIDEOLLAMADA`, `PRESENCIAL` o `AMBAS`. Request: `titulo` 3–120, `descripcion` 10–1000,
  `duracionMinutos` 15–480.
- Solicitud: `horario` `MANANA` o `TARDE`; `modalidad` `VIDEOLLAMADA` o `PRESENCIAL`, compatible con la
  asesoría; `telefono` con el mismo formato que en la compra (`[+0-9 -]{8,16}`); `mensaje` ≤ 1000,
  opcional. `fechaPreferida` debe ser día hábil (lunes a viernes), desde mañana y hasta 90 días (hora
  de Chile). Esos errores responden 400 con `fields` (`fechaPreferida` o `modalidad`).
- **Nombre y correo** no los envía el cliente: el gateway agrega `X-User-Name` y `X-User-Email` de la
  cuenta con sesión, y el servicio los guarda en la solicitud.
- Un cliente no puede tener dos solicitudes `PENDIENTE` para la misma asesoría (409).
- Estados: `PENDIENTE` → `CONFIRMADA` → `REALIZADA`; `CANCELADA` desde `PENDIENTE` o `CONFIRMADA`.
  `REALIZADA` y `CANCELADA` son finales. Una transición no permitida responde 409 con un `message`
  que indica las opciones válidas. Enviar el mismo estado actual (no final) solo actualiza `notaAdmin`.

## Estado de los pedidos (servicio `pedidos`)

`estado` sigue siendo el resultado del pago (`APROBADO` / `RECHAZADO`). Cada pedido trae además
`estadoPedido` y `actualizado` (en `mis-pedidos` y en `GET /api/v1/admin/pedidos`).

- Valores: `RECIBIDO`, `EN_PREPARACION`, `EN_CAMINO` (solo `entrega = domicilio`),
  `LISTO_PARA_RETIRO` (solo `entrega = retiro`), `ENTREGADO`, `CANCELADO`.
- Un pedido aprobado nace en `RECIBIDO`; uno rechazado tiene `estadoPedido = null` y no cambia. Los
  pedidos aprobados anteriores quedan en `RECIBIDO` con una migración idempotente al iniciar.
- Se avanza (o se salta hacia adelante), nunca se retrocede. `CANCELADO` desde cualquier estado no
  final. `ENTREGADO` y `CANCELADO` son finales.

`PATCH /api/v1/admin/pedidos/{id}/estado` (admin) con `{"estado": "EN_PREPARACION"}` devuelve el pedido
actualizado; una transición inválida responde 409 con `message`. Al cancelar se devuelve el stock al
catálogo con una llamada interna idempotente; si el catálogo no responde, la cancelación falla (503) y
se puede reintentar sin sumar stock dos veces.

## Videos

- Con S3: `POST /api/v1/admin/videos` entrega una URL firmada para subir directo al bucket.
- Sin S3 (local): `POST /api/v1/admin/videos/archivo` (admin, multipart `archivo`, MP4 o WEBM, máximo
  60 MB) → `{"url": "/api/v1/videos/<uuid>.mp4"}`. Se revisa la firma del archivo, no solo la
  extensión. Es la única ruta en la que nginx y el gateway aceptan cuerpos de hasta 60 MB (el resto, 6 MB).
- `GET /api/v1/videos/{nombre}` sirve el video desde el volumen `uploads` (o redirige a S3) y admite
  `Range`, para que el reproductor pueda adelantar. El video `templado-chocolate.mp4` viene incluido en
  el catálogo y es el `videoUrl` de `v-templado`.
