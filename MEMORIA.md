# Memoria del proyecto

- 2026-11-27: Estructura inspirada en el ejemplo oficial de WhatsApp (`github.com/WhatsApp/stickers`, carpeta Android): `contents.json`, `assets/<id>/`, `ContentProvider` con autoridad `<applicationId>.stickercontentprovider`, intent `com.whatsapp.intent.action.ENABLE_STICKER_PACK` y consulta de whitelist.
- 2026-11-27: Paquete de ejemplo `1` con 3 stickers WebP 512x512 y tray PNG 96x96 generados con ImageMagick (`convert`); todos por debajo de 100 KB / 50 KB.
- 2026-11-27: Arquitectura sin AndroidX ni Compose: modelos `Sticker`/`StickerPack`, `ContentFileParser`, `StickerContentProvider`, `WhitelistCheck`, `LanzadorWhatsApp`, lista de paquetes y detalle con `GridView`.
- 2026-11-27: No hay `revisar_app` en este turno; la compilación integrada falla por falta de Android SDK, Gradle y AAPT2 (instalar desde Ágora → Android). Validación local: XML/JSON, referencias R y dimensiones de imágenes.
- 2026-11-27: El audio de los stickers es un accesorio guardado por `RepositorioStickers` y reproducido por `ReproductorAudio` dentro de la app; el `ContentProvider` público de WhatsApp sigue sirviendo solo WebP/PNG.
- 2026-11-27: Flujo de creación: `ActividadCrearSticker` -> `ActividadEditorImagen` / `ActividadEditorVideo`; la edición usa `LienzoEditor` (capas) y exporta WebP 512x512; vídeo entrega fotograma + recorte de audio, no WebP animado.
- 2026-11-27: Grabación de voz con `MediaRecorder` (AAC/MPEG-4, máximo 10 s); paquete `creados` con límite de 30 stickers y metadatos `audio_file`, `audio_start_ms`, `audio_duration_ms`.
- 2026-11-27: `ExportadorWhatsApp` valida al menos 3 stickers y delega en `LanzadorWhatsApp`; el botón de cada paquete y el del detalle usan el exportador.
- 2026-11-27: `ImportadorStickers` abre imágenes/vídeos en el editor e importa ZIP leyendo `contents.json` al paquete `creados`; el detalle permite editar stickers guardados con `RepositorioStickers.actualizarSticker`.
- 2026-11-27: `RepositorioStickers` admite varios paquetes internos en `mis_paquetes.json`; solo `creados` cuenta para el límite de 30 stickers.
- 2026-11-27: `ExportadorPaquetes` crea un ZIP con `contents.json` y `assets/<id>/` y lo comparte mediante `ProveedorArchivos` (`<applicationId>.archivos`), sin usar FileProvider de AndroidX.
- 2026-11-27: `ImportadorPaquetes` crea un paquete nuevo desde un ZIP, con identificador `importado_<sello>`, copiando imágenes WebP, audio y tray.
- 2026-11-27: Servidor de comunidad en `server/server.js` (Node sin dependencias): HTML de login/upload, sesiones en `server/data/sesiones.json`, stickers en `server/data/stickers/`, metadatos en `server/data/stickers.json`.
- 2026-11-27: El servidor permite GitHub, Google, Microsoft y un proveedor OIDC genérico mediante variables de entorno en `server/.env`; no hay secretos en el repositorio.
- 2026-11-27: `POST /api/stickers` exige cookie de sesión activa; las rutas de lectura (`/`, `/api/stickers`, `/api/stickers/:id/file`) son públicas; `/api/logout` elimina la sesión.
- 2026-11-27: OAuth usa authorization code con `state`, cookies `HttpOnly`/`SameSite=Lax` y `Secure` cuando `BASE_URL` es HTTPS; los IDs y secretos deben configurarse en el despliegue.
- 2026-11-27: No se desplegó el servidor a un hosting externo porque no hay credenciales de cuenta; queda listo para `npm start` y para publicar en un plan gratuito de Node.
- 2026-11-27: Prueba local del servidor OK: health, sesión anónima/autenticada, rechazo 401 sin sesión, subida, listado y descarga de archivo.
