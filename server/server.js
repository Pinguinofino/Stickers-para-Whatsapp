import http from 'node:http';
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const RAIZ = path.dirname(fileURLToPath(import.meta.url));
const DATOS = path.join(RAIZ, 'data');
const ARCHIVO_STICKERS_DIR = path.join(DATOS, 'stickers');
const ARCHIVO_SESIONES = path.join(DATOS, 'sesiones.json');
const ARCHIVO_STICKERS = path.join(DATOS, 'stickers.json');

cargarEnv();
fs.mkdirSync(ARCHIVO_STICKERS_DIR, { recursive: true });

const PUERTO = Number(process.env.PORT || 8787);
const BASE_URL = (process.env.BASE_URL || `http://localhost:${PUERTO}`).replace(/\/+$/, '');
const SESION_MS = 7 * 24 * 60 * 60 * 1000;
const ESTADO_MS = 10 * 60 * 1000;
const LIMITE_CUERPO = 3 * 1024 * 1024;

const PROVEEDORES = {
  github: {
    nombre: 'GitHub',
    authorize: 'https://github.com/login/oauth/authorize',
    token: 'https://github.com/login/oauth/access_token',
    userinfo: 'https://api.github.com/user',
    scope: 'read:user user:email',
    clientId: process.env.GITHUB_CLIENT_ID,
    clientSecret: process.env.GITHUB_CLIENT_SECRET
  },
  google: {
    nombre: 'Google',
    authorize: 'https://accounts.google.com/o/oauth2/v2/auth',
    token: 'https://oauth2.googleapis.com/token',
    userinfo: 'https://openidconnect.googleapis.com/v1/userinfo',
    scope: 'openid email profile',
    clientId: process.env.GOOGLE_CLIENT_ID,
    clientSecret: process.env.GOOGLE_CLIENT_SECRET
  },
  microsoft: {
    nombre: 'Microsoft',
    authorize: `https://login.microsoftonline.com/${process.env.MICROSOFT_TENANT || 'common'}/oauth2/v2.0/authorize`,
    token: `https://login.microsoftonline.com/${process.env.MICROSOFT_TENANT || 'common'}/oauth2/v2.0/token`,
    userinfo: 'https://graph.microsoft.com/oidc/userinfo',
    scope: 'openid email profile',
    clientId: process.env.MICROSOFT_CLIENT_ID,
    clientSecret: process.env.MICROSOFT_CLIENT_SECRET
  },
  oidc: {
    nombre: process.env.OIDC_NOMBRE || 'OIDC',
    authorize: process.env.OIDC_AUTHORIZE_URL,
    token: process.env.OIDC_TOKEN_URL,
    userinfo: process.env.OIDC_USERINFO_URL,
    scope: process.env.OIDC_SCOPE || 'openid email profile',
    clientId: process.env.OIDC_CLIENT_ID,
    clientSecret: process.env.OIDC_CLIENT_SECRET
  }
};

const MIME_PERMITIDO = {
  webp: 'image/webp',
  png: 'image/png',
  gif: 'image/gif',
  jpg: 'image/jpeg',
  jpeg: 'image/jpeg',
  mp4: 'video/mp4',
  m4a: 'audio/mp4',
  mp3: 'audio/mpeg',
  ogg: 'audio/ogg',
  wav: 'audio/wav'
};

function cargarEnv() {
  try {
    const contenido = fs.readFileSync(path.join(RAIZ, '.env'), 'utf8');
    for (const linea of contenido.split(/\r?\n/)) {
      const recortada = linea.trim();
      if (!recortada || recortada.startsWith('#')) continue;
      const posicion = recortada.indexOf('=');
      if (posicion < 0) continue;
      const clave = recortada.slice(0, posicion).trim();
      const valor = recortada.slice(posicion + 1).trim().replace(/^["']|["']$/g, '');
      if (clave && valor && process.env[clave] === undefined) process.env[clave] = valor;
    }
  } catch (e) {
    return;
  }
}

function leerJson(archivo, valorInicial) {
  try {
    return JSON.parse(fs.readFileSync(archivo, 'utf8'));
  } catch (e) {
    return valorInicial;
  }
}

function escribirJson(archivo, valor) {
  fs.writeFileSync(archivo, JSON.stringify(valor, null, 2));
}

let sesiones = leerJson(ARCHIVO_SESIONES, {});
let stickers = leerJson(ARCHIVO_STICKERS, []);

function guardarSesiones() {
  escribirJson(ARCHIVO_SESIONES, sesiones);
}

function guardarStickers() {
  escribirJson(ARCHIVO_STICKERS, stickers);
}

function limpiarSesiones() {
  const ahora = Date.now();
  for (const [clave, valor] of Object.entries(sesiones)) {
    if (!valor || valor.expira <= ahora) delete sesiones[clave];
  }
}

function proveedoresActivos() {
  return Object.entries(PROVEEDORES).filter(([, config]) =>
    config.authorize && config.token && config.userinfo && config.clientId && config.clientSecret
  );
}

function urlCallback(clave) {
  return `${BASE_URL}/auth/${clave}/callback`;
}

function responderJson(respuesta, estado, datos, cabeceras = {}) {
  respuesta.writeHead(estado, {
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-store',
    ...cabeceras
  });
  respuesta.end(JSON.stringify(datos));
}

function redirigir(respuesta, destino, cabeceras = {}) {
  respuesta.writeHead(302, { Location: destino, 'Cache-Control': 'no-store', ...cabeceras });
  respuesta.end();
}

function escapar(texto) {
  return String(texto ?? '').replace(/[&<>"']/g, caracter => ({
    '&': '&amp;',
    '<': '&lt;',
    '>': '&gt;',
    '"': '&quot;',
    "'": '&#39;'
  })[caracter]);
}

function leerCookies(peticion) {
  const resultado = {};
  for (const parte of (peticion.headers.cookie || '').split(';')) {
    const [clave, valor] = parte.trim().split('=');
    if (clave && valor) resultado[clave] = decodeURIComponent(valor);
  }
  return resultado;
}

function sesionActiva(peticion) {
  const id = leerCookies(peticion).sid;
  const sesion = sesiones[id];
  if (!sesion || sesion.expira <= Date.now()) return null;
  return { id, ...sesion };
}

function cookieSesion(id) {
  const seguro = BASE_URL.startsWith('https://') ? '; Secure' : '';
  return `sid=${encodeURIComponent(id)}; Path=/; HttpOnly; SameSite=Lax; Max-Age=${Math.floor(SESON_MS / 1000)}${seguro}`;
}

function leerCuerpo(peticion) {
  return new Promise((resolver, rechazar) => {
    let tamano = 0;
    const partes = [];
    peticion.on('data', parte => {
      tamano += parte.length;
      if (tamano > LIMITE_CUERPO) {
        rechazar(new Error('Cuerpo demasiado grande'));
        peticion.destroy();
        return;
      }
      partes.push(parte);
    });
    peticion.on('end', () => resolver(Buffer.concat(partes).toString('utf8')));
    peticion.on('error', rechazar);
  });
}

async function intercambiarCodigo(clave, config, codigo) {
  const cuerpo = new URLSearchParams({
    client_id: config.clientId,
    client_secret: config.clientSecret,
    code: codigo,
    grant_type: 'authorization_code',
    redirect_uri: urlCallback(clave)
  });
  const respuesta = await fetch(config.token, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/x-www-form-urlencoded',
      Accept: 'application/json',
      'User-Agent': 'stickers-comunidad'
    },
    body: cuerpo
  });
  const datos = await respuesta.json().catch(() => ({}));
  if (!respuesta.ok || !datos.access_token) throw new Error('No se pudo obtener el token');
  return datos.access_token;
}

async function obtenerUsuario(clave, config, token) {
  const respuesta = await fetch(config.userinfo, {
    headers: {
      Authorization: `Bearer ${token}`,
      Accept: 'application/json',
      'User-Agent': 'stickers-comunidad'
    }
  });
  if (!respuesta.ok) throw new Error('No se pudo leer el perfil');
  const datos = await respuesta.json();
  const id = datos.id ?? datos.sub ?? datos.user?.id ?? datos.login ?? '';
  return {
    proveedor: clave,
    id: String(id),
    nombre: String(datos.name ?? datos.login ?? datos.user?.name ?? ''),
    email: String(datos.email ?? '')
  };
}

function pagina(sesion) {
  const enlaces = proveedoresActivos()
    .map(([clave, config]) => `<a class="boton" href="/auth/${encodeURIComponent(clave)}">Entrar con ${escapar(config.nombre)}</a>`)
    .join('');
  const formulario = sesion ? `
    <section>
      <h2>Subir sticker</h2>
      <form id="formulario">
        <input id="nombre" type="text" maxlength="80" placeholder="Nombre del sticker" required>
        <input id="archivo" type="file" accept=".webp,.png,.gif,.jpg,.jpeg,.mp4,.m4a,.mp3,.ogg,.wav" required>
        <button type="submit">Subir</button>
      </form>
      <p id="estado"></p>
      <form method="post" action="/api/logout"><button type="submit">Cerrar sesión</button></form>
    </section>` : '<p>Inicia sesión para subir stickers a la comunidad.</p>';
  const lista = stickers.slice().reverse().map(sticker => `
    <li><a href="/api/stickers/${encodeURIComponent(sticker.id)}/file">${escapar(sticker.nombre)}</a> · ${escapar(sticker.autor)} · ${Number(sticker.tamano || 0)} bytes</li>
  `).join('');
  return `<!doctype html>
<html lang="es"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Stickers de la comunidad</title><style>
body{font-family:system-ui,sans-serif;max-width:780px;margin:2rem auto;padding:0 1rem;color:#222}
.boton{display:inline-block;margin:.25rem;padding:.6rem .9rem;background:#222;color:#fff;text-decoration:none;border-radius:.4rem}
input,button{display:block;margin:.5rem 0;padding:.6rem;width:100%;box-sizing:border-box}li{margin:.35rem 0}
</style></head><body>
<h1>Stickers de la comunidad</h1>
<nav>${enlaces || '<p>No hay proveedores configurados.</p>'}</nav>
${sesion ? `<p>Sesión activa: ${escapar(sesion.usuario.nombre || sesion.usuario.email || sesion.usuario.id)}</p>` : ''}
${formulario}
<h2>Publicados</h2><ul>${lista || '<li>Todavía no hay stickers.</li>'}</ul>
${sesion ? `<script>
const estado=document.getElementById('estado');
document.getElementById('formulario').addEventListener('submit',async evento=>{
 evento.preventDefault();
 estado.textContent='Subiendo…';
 const archivo=document.getElementById('archivo').files[0];
 if(!archivo){estado.textContent='Elige un archivo';return}
 const base64=await new Promise(resolver=>{const lector=new FileReader();lector.onload=()=>resolver(String(lector.result).split(',')[1]);lector.readAsDataURL(archivo)});
 const respuesta=await fetch('/api/stickers',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({nombre:document.getElementById('nombre').value,archivo:archivo.name,dataBase64:base64})});
 if(respuesta.ok){estado.textContent='Sticker publicado';location.reload()}else{const datos=await respuesta.json().catch(()=>({}));estado.textContent=datos.error||'No se pudo publicar'}
});
</script>` : ''}
</body></html>`;
}

async function enrutar(peticion, respuesta) {
  const url = new URL(peticion.url, BASE_URL);
  const ruta = url.pathname;
  const metodo = peticion.method;

  limpiarSesiones();

  if (ruta === '/health') return responderJson(respuesta, 200, { ok: true });

  if (metodo === 'GET' && ruta === '/') {
    respuesta.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8', 'Cache-Control': 'no-store' });
    return respuesta.end(pagina(sesionActiva(peticion)));
  }

  if (metodo === 'GET' && ruta === '/api/providers') {
    return responderJson(respuesta, 200, proveedoresActivos().map(([clave, config]) => ({
      clave,
      nombre: config.nombre,
      url: `/auth/${encodeURIComponent(clave)}`
    })));
  }

  if (metodo === 'GET' && ruta === '/api/session') {
    const sesion = sesionActiva(peticion);
    return responderJson(respuesta, 200, sesion ? { usuario: sesion.usuario } : null);
  }

  if (metodo === 'POST' && ruta === '/api/logout') {
    const sesion = sesionActiva(peticion);
    if (sesion) {
      delete sesiones[sesion.id];
      guardarSesiones();
    }
    respuesta.writeHead(302, { Location: '/', 'Set-Cookie': 'sid=; Path=/; HttpOnly; SameSite=Lax; Max-Age=0' });
    return respuesta.end();
  }

  if (metodo === 'GET' && ruta.startsWith('/auth/') && ruta.endsWith('/callback')) {
    const clave = ruta.split('/')[2];
    const config = PROVEEDORES[clave];
    if (!config || !config.clientId || !config.clientSecret) {
      return responderJson(respuesta, 400, { error: 'Proveedor no configurado' });
    }
    const estado = url.searchParams.get('state');
    const guardado = sesiones[`state:${estado}`];
    if (!guardado || guardado.proveedor !== clave || guardado.expira <= Date.now()) {
      return responderJson(respuesta, 400, { error: 'Estado de login no válido' });
    }
    delete sesiones[`state:${estado}`];
    const codigo = url.searchParams.get('code');
    if (!codigo) return responderJson(respuesta, 400, { error: 'No se recibió el código' });

    const token = await intercambiarCodigo(clave, config, codigo);
    const usuario = await obtenerUsuario(clave, config, token);
    const id = crypto.randomBytes(24).toString('hex');
    sesiones[id] = { usuario, expira: Date.now() + SESION_MS };
    guardarSesiones();
    respuesta.writeHead(302, { Location: '/', 'Set-Cookie': cookieSesion(id) });
    return respuesta.end();
  }

  if (metodo === 'GET' && ruta.startsWith('/auth/')) {
    const clave = ruta.split('/')[2];
    const config = PROVEEDORES[clave];
    if (!config || !config.authorize || !config.clientId || !config.clientSecret) {
      return responderJson(respuesta, 400, { error: 'Proveedor no configurado' });
    }
    const estado = crypto.randomBytes(16).toString('hex');
    sesiones[`state:${estado}`] = { proveedor: clave, expira: Date.now() + ESTADO_MS };
    guardarSesiones();
    const destino = new URL(config.authorize);
    destino.searchParams.set('client_id', config.clientId);
    destino.searchParams.set('redirect_uri', urlCallback(clave));
    destino.searchParams.set('response_type', 'code');
    destino.searchParams.set('scope', config.scope);
    destino.searchParams.set('state', estado);
    return redirigir(respuesta, destino.toString());
  }

  if (metodo === 'GET' && ruta === '/api/stickers') {
    return responderJson(respuesta, 200, stickers.slice().reverse());
  }

  const coincidenciaArchivo = ruta.match(/^\/api\/stickers\/([^/]+)\/file$/);
  if (metodo === 'GET' && coincidenciaArchivo) {
    const sticker = stickers.find(item => item.id === coincidenciaArchivo[1]);
    if (!sticker || path.basename(sticker.archivo) !== sticker.archivo) {
      return responderJson(respuesta, 404, { error: 'Sticker no encontrado' });
    }
    const archivo = path.join(ARCHIVO_STICKERS_DIR, sticker.archivo);
    if (!fs.existsSync(archivo)) return responderJson(respuesta, 404, { error: 'Archivo no encontrado' });
    const tamano = fs.statSync(archivo).size;
    respuesta.writeHead(200, {
      'Content-Type': sticker.tipo || 'application/octet-stream',
      'Content-Length': tamano
    });
    return fs.createReadStream(archivo).pipe(respuesta);
  }

  if (metodo === 'POST' && ruta === '/api/stickers') {
    const sesion = sesionActiva(peticion);
    if (!sesion) return responderJson(respuesta, 401, { error: 'Sesión activa requerida' });

    const texto = await leerCuerpo(peticion);
    const datos = JSON.parse(texto || '{}');
    const nombre = String(datos.nombre || '').trim().slice(0, 80) || 'Sticker';
    const archivoOriginal = String(datos.archivo || '').trim();
    const extension = archivoOriginal.substring(archivoOriginal.lastIndexOf('.') + 1).toLowerCase();
    const tipo = MIME_PERMITIDO[extension];
    if (!tipo) return responderJson(respuesta, 400, { error: 'Extensión no permitida' });

    const base64 = String(datos.dataBase64 || '').replace(/^data:[^;]+;base64,/, '').replace(/\s+/g, '');
    if (!base64 || !/^[A-Za-z0-9+/=]+$/.test(base64)) {
      return responderJson(respuesta, 400, { error: 'Archivo no válido' });
    }
    const contenido = Buffer.from(base64, 'base64');
    if (contenido.length === 0 || contenido.length > 2 * 1024 * 1024) {
      return responderJson(respuesta, 400, { error: 'Tamaño no válido' });
    }

    const id = crypto.randomUUID();
    const nombreArchivo = `${id}.${extension}`;
    fs.writeFileSync(path.join(ARCHIVO_STICKERS_DIR, nombreArchivo), contenido);
    stickers.push({
      id,
      nombre,
      archivo: nombreArchivo,
      tipo,
      tamano: contenido.length,
      autor: sesion.usuario.nombre || sesion.usuario.email || sesion.usuario.id || 'Usuario',
      fecha: new Date().toISOString()
    });
    guardarStickers();
    return responderJson(respuesta, 201, { id, url: `/api/stickers/${id}/file` });
  }

  return responderJson(respuesta, 404, { error: 'Ruta no encontrada' });
}

const servidor = http.createServer((peticion, respuesta) => {
  enrutar(peticion, respuesta).catch(error => {
    if (!respuesta.headersSent) responderJson(respuesta, 500, { error: error.message || 'Error interno' });
  });
});

servidor.listen(PUERTO, () => {
  console.log(`Servidor de stickers en ${BASE_URL}`);
  const activos = proveedoresActivos().map(([clave]) => clave);
  console.log(`Proveedores configurados: ${activos.length ? activos.join(', ') : 'ninguno'}`);
});
