# Endpoints y conexión desde Android

## URL base

| Cliente | URL base en desarrollo |
|---|---|
| Navegador o herramientas en la computadora del backend | `http://localhost:8000/api/v1/` |
| Emulador estándar de Android Studio | `http://10.0.2.2:8000/api/v1/` |
| Celular físico en la misma red | `http://<IP_LOCAL_DE_TU_COMPUTADORA>:8000/api/v1/` |

Ejemplo para celular: `http://192.168.1.100:8000/api/v1/`. Esta IP es ilustrativa;
reemplázala por la IP real de la computadora que ejecuta Django. `localhost` en
Android apunta al propio dispositivo, no a tu computadora.

En producción, usa la URL HTTPS del backend desplegado.

## Preparar el backend

Para la instalación inicial, sigue el [README](README.md). Con el entorno virtual
activado y las dependencias instaladas, aplica las migraciones e inicia Django:

```bash
python manage.py migrate
python manage.py runserver 0.0.0.0:8000
```

`0.0.0.0` es la dirección de escucha del servidor, no la URL que debes usar en Android.

En `.env`, configura los hosts permitidos. Para un celular físico, agrega la IP
real de tu computadora, sin protocolo ni puerto:

```dotenv
ALLOWED_HOSTS=localhost,127.0.0.1,10.0.2.2,192.168.1.100
```

Reemplaza `192.168.1.100` por tu IP. Reinicia Django después de cambiar `.env`.
El celular y la computadora deben estar en la misma red, y el firewall debe
permitir conexiones al puerto 8000. Una red de invitados puede bloquear la
comunicación entre dispositivos.

## Configurar Android Kotlin

Una app nativa que usa Retrofit u OkHttp **no necesita CORS**. CORS se aplica a
solicitudes del navegador; si tu app usa una WebView con JavaScript, ese caso sí
puede requerir configuración CORS. `ALLOWED_HOSTS` de Django es una configuración
distinta y sí debe aceptar el host utilizado.

Agrega el permiso de Internet fuera de `<application>` en
`app/src/main/AndroidManifest.xml`:

```xml
<uses-permission android:name="android.permission.INTERNET" />
```

Para permitir HTTP solo en la variante de desarrollo, crea o adapta
`app/src/debug/AndroidManifest.xml`:

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application android:usesCleartextTraffic="true" />
</manifest>
```

Si la app ya define `android:networkSecurityConfig`, adapta esa configuración
para permitir HTTP en desarrollo. Usa HTTPS en producción.

Ejemplo de URL base para Retrofit con el emulador:

```kotlin
const val BASE_URL = "http://10.0.2.2:8000/api/v1/"
```

Conserva la barra final. Las rutas relativas de Retrofit deben ser, por ejemplo,
`auth/login/` y `reports/`, sin una barra inicial que descarte `/api/v1/`.

## Autenticación

Registro, login, refresh y verificación de token son públicos. Los endpoints de
negocio requieren un token de acceso.

Login: `POST /api/v1/auth/login/`, con `Content-Type: application/json`:

```json
{
  "username": "tu_usuario",
  "password": "tu_contraseña"
}
```

La respuesta contiene `access`, `refresh` y `user`. Para acceder, por ejemplo,
a `GET /api/v1/auth/me/`, envía:

```http
Authorization: Bearer <access_token>
```

Cuando expire el acceso, llama a `POST /api/v1/auth/refresh/`:

```json
{
  "refresh": "<refresh_token>"
}
```

Guarda el nuevo `access` y el nuevo `refresh` que devuelve la API: la rotación
de refresh tokens está activada. Según la configuración actual, el acceso dura
60 minutos y el refresh 30 días.

## Autenticación y perfil

| Métodos | Endpoint | Función |
|---|---|---|
| POST | `/api/v1/auth/register/` | Registrar un usuario |
| POST | `/api/v1/auth/login/` | Obtener tokens y datos del usuario |
| POST | `/api/v1/auth/refresh/` | Renovar tokens |
| POST | `/api/v1/auth/verify/` | Verificar un token |
| GET, PUT, PATCH | `/api/v1/auth/me/` | Consultar o actualizar tu perfil |

## Recursos

Cada endpoint de colección admite **GET** (listar) y **POST** (crear).
Cada endpoint de detalle admite **GET** (consultar), **PUT** (actualizar),
**PATCH** (actualizar parcialmente) y **DELETE** (eliminar).

| Recurso | Colección | Detalle |
|---|---|---|
| Áreas | `/api/v1/auth/areas/` | `/api/v1/auth/areas/{id}/` |
| Reportes | `/api/v1/reports/` | `/api/v1/reports/{id}/` |
| Categorías | `/api/v1/categories/` | `/api/v1/categories/{id}/` |
| Matrices IPERC | `/api/v1/iperc/matrices/` | `/api/v1/iperc/matrices/{id}/` |
| Entradas IPERC | `/api/v1/iperc/entries/` | `/api/v1/iperc/entries/{id}/` |
| Artículos EPP | `/api/v1/epp/items/` | `/api/v1/epp/items/{id}/` |
| Entregas EPP | `/api/v1/epp/deliveries/` | `/api/v1/epp/deliveries/{id}/` |
| Programaciones de inspección | `/api/v1/inspections/schedules/` | `/api/v1/inspections/schedules/{id}/` |
| Inspecciones | `/api/v1/inspections/` | `/api/v1/inspections/{id}/` |
| Experimentos | `/api/v1/experiments/` | `/api/v1/experiments/{key}/` |

Los experimentos usan su clave, por ejemplo `report_form`, en lugar de un ID.
Las listas de recursos usan paginación de 20 elementos por página; acepta
`?page=2`. La respuesta paginada contiene `count`, `next`, `previous` y `results`.

## Acciones y métricas

| Método | Endpoint | Función |
|---|---|---|
| POST | `/api/v1/reports/{id}/assign/` | Asignar responsable |
| POST | `/api/v1/reports/{id}/close/` | Cerrar un reporte |
| POST | `/api/v1/reports/{id}/change-status/` | Cambiar el estado de un reporte |
| POST | `/api/v1/inspections/schedules/{id}/generate-next/` | Generar la siguiente inspección |
| POST | `/api/v1/inspections/{id}/complete/` | Completar una inspección |
| GET | `/api/v1/metrics/mttr/` | Tiempo medio de resolución; acepta `?days=90` |
| GET | `/api/v1/metrics/reports-summary/` | Conteos por estado, tipo, severidad y área |
| GET | `/api/v1/metrics/inspection-compliance/` | Cumplimiento de inspecciones; acepta `?days=90` |
| GET | `/api/v1/experiments/my-variant/` | Variante asignada; acepta `?key=report_form` |
| GET | `/api/v1/experiments/{key}/results/` | Resultados del experimento |

Las tres acciones de reportes requieren privilegios de gestión.

## Otras rutas

| Método | Ruta | Función |
|---|---|---|
| GET | `/api/v1/` | Raíz del router DRF |
| GET | `/api/v1/auth/` | Raíz del router de autenticación, con enlace a áreas |
| GET | `/api/schema/` | Esquema OpenAPI |
| GET | `/api/docs/` | Documentación Swagger |
| Varios | `/admin/` y sus subrutas | Administración Django |
| GET | `/media/{path}` | Archivos subidos, solo cuando `DEBUG=True` |

DRF también ofrece `OPTIONS`, `HEAD` donde admite GET y variantes con sufijo
de formato para las rutas generadas por sus routers.

Swagger local: `http://localhost:8000/api/docs/`. Desde el emulador, usa
`http://10.0.2.2:8000/api/docs/`; desde el celular, reemplaza el host por la IP
de tu computadora. Consulta el esquema y los serializers para los campos de
entrada y salida de cada recurso; este documento es un inventario de rutas y
una guía de conexión.

## Fuentes

Inventario basado en [rutas principales](config/urls.py),
[configuración](config/settings.py) y las rutas y vistas de cada aplicación:

- Cuentas: [rutas](apps/accounts/urls.py), [vistas](apps/accounts/views.py), [serializers](apps/accounts/serializers.py)
- Reportes: [rutas](apps/reports/urls.py), [vistas](apps/reports/views.py)
- IPERC: [rutas](apps/iperc/urls.py), [vistas](apps/iperc/views.py)
- EPP: [rutas](apps/epp/urls.py), [vistas](apps/epp/views.py)
- Inspecciones: [rutas](apps/inspections/urls.py), [vistas](apps/inspections/views.py)
- Experimentos: [rutas](apps/experiments/urls.py), [vistas](apps/experiments/views.py)
