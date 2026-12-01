package cl.mastermartini.controller;
import cl.mastermartini.service.UsuarioService;
import jakarta.servlet.http.*;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.client.RestClient;
@io.swagger.v3.oas.annotations.Hidden @RestController public class GatewayController {
 /** Límite general del cuerpo (imágenes de 5 MB + multipart) y el de la subida local de videos. */
 static final int MAX_CUERPO=6*1024*1024, MAX_CUERPO_VIDEO=61*1024*1024;
 static final String RUTA_VIDEO_LOCAL="/api/v1/admin/videos/archivo";
 private final UsuarioService users;private final String catalog,orders,classes,content,key;private final RestClient client;
 private final cl.mastermartini.security.IpCliente ipCliente;
 public GatewayController(cl.mastermartini.security.IpCliente ipCliente,UsuarioService users,@Value("${app.catalog-url}")String catalog,@Value("${app.orders-url}")String orders,@Value("${app.classes-url}")String classes,@Value("${app.content-url:http://contenidos:8080}")String content,@Value("${app.service-key}")String key){
  this.ipCliente=ipCliente;this.users=users;this.catalog=catalog;this.orders=orders;this.classes=classes;this.content=content;this.key=key;
  // Cliente HTTP de Java: admite PATCH (HttpURLConnection no). Las redirecciones (imágenes y videos en S3)
  // se devuelven al cliente; el gateway no las sigue.
  var http=java.net.http.HttpClient.newBuilder().version(java.net.http.HttpClient.Version.HTTP_1_1).followRedirects(java.net.http.HttpClient.Redirect.NEVER).connectTimeout(java.time.Duration.ofSeconds(2)).build();
  var f=new org.springframework.http.client.JdkClientHttpRequestFactory(http);f.setReadTimeout(java.time.Duration.ofSeconds(30));client=RestClient.builder().requestFactory(f).build();
 }
 /** Servicio interno que atiende cada ruta pública de la API. */
 enum Destino{CATALOGO,PEDIDOS,CLASES,CONTENIDOS}
 static Destino destino(String path){
  if(path.startsWith("/api/v1/pedidos")||path.equals("/api/v1/admin/pedidos")||path.startsWith("/api/v1/admin/pedidos/"))return Destino.PEDIDOS;
  if(path.startsWith("/api/v1/clases")||path.startsWith("/api/v1/inscripciones")||path.equals("/api/v1/contactos")||path.equals("/api/v1/asistente")||path.equals("/api/v1/admin/inscripciones")||path.equals("/api/v1/admin/contactos")||path.equals("/api/v1/admin/asistente/consultas"))return Destino.CLASES;
  if(path.equals("/api/v1/contenidos")||path.startsWith("/api/v1/contenidos/")||path.equals("/api/v1/asesorias")||path.startsWith("/api/v1/asesorias/")||path.equals("/api/v1/admin/contenidos")||path.startsWith("/api/v1/admin/contenidos/")||path.equals("/api/v1/admin/asesorias")||path.startsWith("/api/v1/admin/asesorias/"))return Destino.CONTENIDOS;
  return Destino.CATALOGO;
 }
 static int limiteCuerpo(String path){return path.equals(RUTA_VIDEO_LOCAL)?MAX_CUERPO_VIDEO:MAX_CUERPO;}
 @RequestMapping({"/api/v1/productos","/api/v1/productos/**","/api/v1/imagenes/**","/api/v1/novedades","/api/v1/novedades/**","/api/v1/pedidos","/api/v1/pedidos/**","/api/v1/clases","/api/v1/inscripciones/**","/api/v1/inscripciones","/api/v1/contactos","/api/v1/asistente","/api/v1/admin/pedidos","/api/v1/admin/pedidos/**","/api/v1/admin/inscripciones","/api/v1/admin/contactos","/api/v1/admin/asistente/consultas","/api/v1/admin/novedades","/api/v1/admin/novedades/**","/api/v1/admin/imagenes","/api/v1/admin/videos","/api/v1/admin/videos/archivo","/api/v1/videos/**","/api/imagenes/**","/api/videos/**","/api/v1/favoritos/**","/api/v1/favoritos","/api/v1/resenas/**",
  "/api/v1/contenidos","/api/v1/contenidos/**","/api/v1/asesorias","/api/v1/asesorias/**","/api/v1/admin/contenidos","/api/v1/admin/contenidos/**","/api/v1/admin/asesorias","/api/v1/admin/asesorias/**"})
 public ResponseEntity<byte[]> proxy(HttpServletRequest r)throws java.io.IOException {
  String path=r.getRequestURI();
  // Compatibilidad: imágenes y videos guardados antes del versionado apuntan a /api/imagenes y /api/videos.
  if(path.startsWith("/api/imagenes/")||path.startsWith("/api/videos/"))path="/api/v1"+path.substring(4);
  String target=switch(destino(path)){case PEDIDOS->orders;case CLASES->classes;case CONTENIDOS->content;default->catalog;};
  var req=client.method(HttpMethod.valueOf(r.getMethod())).uri(target+path+(r.getQueryString()==null?"":"?"+r.getQueryString())).header("X-Service-Key",key);
  if(r.getUserPrincipal()!=null){var u=users.obtener(r.getUserPrincipal().getName());req.header("X-User-Id",u.getId().toString()).header("X-User-Role",u.getRol()).header("X-User-Name",java.net.URLEncoder.encode(u.getNombre(),java.nio.charset.StandardCharsets.UTF_8)).header("X-User-Email",java.net.URLEncoder.encode(u.getEmail(),java.nio.charset.StandardCharsets.UTF_8));}
  // nginx agrega la IP real al final de X-Forwarded-For; los valores anteriores los puede inventar el cliente.
  if(path.equals("/api/v1/asistente")){req.header("X-Client-Ip",ipCliente.de(r));}
  if(r.getContentType()!=null)req.header("Content-Type",r.getContentType());
  // Los reproductores de video piden el archivo por partes (Range).
  if(r.getHeader("Range")!=null&&path.startsWith("/api/v1/videos/"))req.header("Range",r.getHeader("Range"));
  int limite=limiteCuerpo(path);
  byte[] body=r.getInputStream().readNBytes(limite+1);if(body.length>limite)return ResponseEntity.status(413).contentType(MediaType.APPLICATION_JSON).body(("{\"message\":\"El archivo supera el máximo de "+(limite/1024/1024-1)+" MB.\"}").getBytes(java.nio.charset.StandardCharsets.UTF_8));if(body.length>0)req.body(body);
  try{return req.exchange((request,response)->{var headers=new HttpHeaders();for(String name:List.of("Content-Type","Location","Cache-Control","X-Content-Type-Options","Accept-Ranges","Content-Range")){var value=response.getHeaders().get(name);if(value!=null)headers.put(name,value);}return new ResponseEntity<>(response.getBody().readAllBytes(),headers,response.getStatusCode());});}
  catch(org.springframework.web.client.RestClientException e){return ResponseEntity.status(503).contentType(MediaType.APPLICATION_JSON).body("{\"message\":\"Servicio temporalmente no disponible.\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8));}
 }
}
