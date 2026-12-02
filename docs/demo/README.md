# Demo local de reportes SST

Empresa: **Constructora Los Andes S.A.C. (DEMO)**. ID de empresa: **2**. RUC de ejemplo: **20123456789**. Área: **Almacén**, ID **2**.

| Rol | Usuario | Contraseña de demostración | ID de usuario |
|---|---|---|---|
| Operario | `operario_demo` | `DemoSST2026!` | 2 |
| Supervisor | `supervisor_demo` | `DemoSST2026!` | 3 |

Las cuentas se crearon en la base SQLite local de `sst-api` y ambas tienen asignado el formulario rápido para facilitar la demostración. Esta asignación manual de prueba no es evidencia de un experimento aleatorio ni debe interpretarse como resultado del estudio.

## Iniciar el backend

Desde `sst-api`, si el puerto 8000 todavía no está ocupado por el servidor:

```sh
DEBUG=True .venv/bin/python manage.py runserver 0.0.0.0:8000 --noreload
```

La app debug usa `http://10.0.2.2:8000/api/v1/`. `DEBUG=True` permite servir las fotos locales bajo `/media/` en esta demostración.

## Imagen para adjuntar

Archivo del proyecto: [piso-mojado-ejemplo.png](piso-mojado-ejemplo.png).

Ruta en el emulador `Medium_Phone_API_36.0`: `/sdcard/Pictures/SST/piso-mojado-ejemplo.png`.

Es una imagen sintética creada con la herramienta integrada `image_gen`, no evidencia de un incidente real. El [prompt](prompt-imagen.txt) se conserva junto al archivo.

Para copiarla a otro emulador conectado, desde `sst-mobile`:

```sh
adb shell mkdir -p /sdcard/Pictures/SST
adb push docs/demo/piso-mojado-ejemplo.png /sdcard/Pictures/SST/piso-mojado-ejemplo.png
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/SST/piso-mojado-ejemplo.png
```

## Recorrido

1. Inicia sesión como `operario_demo`.
2. Pulsa **Reportar un peligro** → **Una condición insegura** → **Piso mojado sin señalizar**.
3. Pulsa **Elegir imagen** y selecciona la foto del piso mojado; también puedes usar **Tomar foto** para la cámara.
4. Selecciona severidad y pulsa **Enviar reporte**. El registro se guarda primero en el dispositivo y se sube cuando hay conexión.
5. Entra a **Reportes** y usa **Actualizar** si todavía no aparece el registro remoto. Los pendientes se muestran por separado.
6. Desde **Mi perfil**, cierra sesión e ingresa como `supervisor_demo`.
7. En **Reportes**, abre el reporte del operario. El supervisor puede asignarlo, cambiar su estado o cerrarlo con una acción correctiva. Para asignarlo al propio supervisor, usa el ID **3**.

La imagen elegida se copia a los archivos privados de la app para conservarla aunque expire el acceso temporal del selector. Al elegir una imagen de galería se limpian las coordenadas anteriores: no se atribuye la ubicación actual a una foto preexistente.

La correspondencia con historias de usuario está en [TRAZABILIDAD_US.md](../TRAZABILIDAD_US.md).
