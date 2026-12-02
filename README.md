# sst-mobile

App Android del sistema de gestión de **Seguridad y Salud en el Trabajo** (Ley 29783 — Perú).
La usa el operario en campo para reportar actos y condiciones inseguras en segundos.
Consume el mismo API que el panel web: [`sst-api`](https://github.com/sst-peru/sst-api).

## Stack

Kotlin 2.0 · Jetpack Compose (Material 3) · Retrofit + Gson · Room · WorkManager · DataStore · Coil

## Abrirlo

1. Android Studio → **Open** → esta carpeta. Gradle sincroniza solo.
2. Levanta `sst-api` en tu PC (`python manage.py runserver 0.0.0.0:8000`).
3. Corre la app en un emulador (API 26+) y entra con `operario1` / `demo12345`.
4. `bash scripts/setup-hooks.sh` para activar la validación de commits.

La URL por defecto es `http://10.0.2.2:8000/api/v1/`. Para cambiarla define
`apiBaseUrl` en las propiedades de Gradle (o usa `-PapiBaseUrl=...` al compilar).
En un celular físico usa la IP de tu PC y agrégala a `ALLOWED_HOSTS` del backend.
HTTP se permite solo en debug; configura una URL HTTPS para release.

La app cubre los módulos de `sst-api`, agrupados en el inicio:

- **Hallazgos y accidentes:** reportes (con opción anónima), accidentes e incidentes con
  investigación, aviso al MTPE y cierre, medidas correctivas y enfermedades ocupacionales.
- **Riesgos y agentes:** matrices y entradas IPERC, monitoreo y mediciones de agentes,
  mapas de riesgos (solo consulta) y señalización.
- **EPP, inspecciones y capacitación:** entregas con conformidad, programaciones e
  inspecciones (con hallazgo generado), capacitaciones con asistencia, inducciones y simulacros.
- **Documentos y plan anual:** documentos del SGSST con versiones, publicación y constancia
  de recepción; plan anual con actividades y avance.
- **Comité, contratistas y permisos:** comité, integrantes, actas, acuerdos, elecciones;
  contratistas, sus documentos y permisos de trabajo de alto riesgo con autorización.
- **Cuenta:** registro por RUC, registro de empresa, recuperación de contraseña, privacidad
  y ubicación, avisos y preferencias, datos de la empresa y cierre de sesión en todos los
  dispositivos. Gestión: usuarios, auditoría e indicadores.

Casi todos los módulos se declaran en `ResourceCatalog` (campos, filtros, acciones) y los
permisos por rol en `domain/AccessPolicy`, que replica las reglas del backend.
Consulta la [cobertura y validación manual](docs/INTEGRACION_API.md).

## Estructura

```
app/src/main/java/pe/sst/app/
├── SstApplication.kt          AppContainer: inyección de dependencias a mano
├── MainActivity.kt
├── data/
│   ├── remote/                Retrofit: ApiService, DTOs, AuthInterceptor, ApiClient
│   ├── local/                 Room (cola de reportes) y DataStore (tokens, variante A/B)
│   └── repository/            AuthRepository, ReportRepository, WorkspaceRepository
├── sync/ReportSyncWorker.kt   sube la cola cuando vuelve la red
├── feature/
│   ├── auth/                  login y registro
│   ├── reports/               formularios rápido/largo, foto y GPS
│   └── workspace/             módulos, listados, detalle, formularios, métricas y perfil
└── ui/                        tema y navegación
```

## Las tres decisiones que sostienen la app

**1. Offline primero, no "offline si falla".** Todo reporte se guarda en Room *antes* de intentar
subirlo, y el operario ve "guardado" de inmediato. `ReportSyncWorker` (WorkManager) espera la
conexión y reintenta con backoff. Nunca se hace esperar al operario por la red: esa espera es
exactamente lo que hace que deje de reportar.

**2. Sin duplicados al sincronizar.** Cada reporte lleva un `client_uuid` generado en el celular.
Si la subida se corta a medias y se reintenta, el backend reconoce el uuid y devuelve el reporte
que ya tenía en vez de crear otro. Además se manda `occurred_at`, así un reporte hecho el lunes
en la mina y sincronizado el miércoles conserva su fecha real.

**3. El A/B test vive en una sola pantalla.** `NewReportScreen` lee la variante asignada al usuario
y muestra `QuickReportForm` (3 pasos: qué viste → qué tipo → foto y enviar) o `LongReportForm`
(formulario tradicional con todos los campos obligatorios). Todo lo demás es idéntico para los dos
grupos, así la única diferencia medida es el formulario. La variante se guarda en DataStore al
entrar, de modo que el experimento también funciona sin señal.

## Permisos y por qué

| Permiso | Para qué |
|---------|----------|
| `INTERNET`, `ACCESS_NETWORK_STATE` | Hablar con el API y saber cuándo hay red |
| Cámara del sistema | Captura de evidencia mediante la app de cámara; no requiere permiso de cámara propio |
| `ACCESS_FINE_LOCATION` | Geolocalizar dónde fue. Se pide **después** de la foto, cuando ya se entiende para qué; si se rechaza, el reporte se envía sin GPS |

## Pendiente (buenos candidatos a ramas `feature/`)

- Firma manuscrita de entrega EPP (el API actual registra conformidad booleana)
- Notificaciones push: el backend ya expone `notifications/devices/`; falta integrar Firebase
- Subida de archivos: plano del mapa de riesgos, documento firmado y archivos de contratistas
- Exportaciones a Excel/PDF (`exports/`), pensadas hoy para el panel web

## Cómo contribuir

Ramas, Conventional Commits y merges: ver [CONTRIBUTING.md](CONTRIBUTING.md).
