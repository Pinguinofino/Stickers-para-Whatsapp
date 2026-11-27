# Stickers para Whatsapp

Proyecto Android creado con Hefesto.

- **Paquete:** `com.ejemplo.stickersparawhatsapp` (aparece en `app/build.gradle.kts`, en `namespace` y `applicationId`).
- **Pantalla:** `app/src/main/res/layout/actividad_principal.xml`.
- **Comportamiento:** `ActividadPrincipal` lista los paquetes de `assets/contents.json`,
  `ActividadDetallePaquete` muestra sus stickers y `StickerContentProvider` se los expone a WhatsApp.
- **Compilar:** pestaña Archivos → el martillo (necesita la toolchain Android de Ágora).

Para añadir paquetes, crea una carpeta `assets/<id>` con los WebP de 512x512 y el icono PNG de
96x96, y referéncialos en `assets/contents.json`. Los colores están en `res/values/colores.xml`.
