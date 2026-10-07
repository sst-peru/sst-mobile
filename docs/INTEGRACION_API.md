# Integración móvil del API

El inventario es `endpoints.md`. Los campos, valores de enum, relaciones, cuerpos de las
acciones y propiedades de solo lectura se contrastaron con los serializers, modelos,
vistas y routers de `../sst-api/apps/`.

## Cobertura

| Endpoint relativo a `/api/v1/` | Acceso en la app |
|---|---|
| `auth/register/`, `auth/login/` | Crear cuenta e iniciar sesión |
| `auth/refresh/` | Renovación automática ante 401, con rotación del refresh |
| `auth/verify/` | Mi perfil → Comprobar sesión |
| `auth/me/` | Perfil y edición; consulta del usuario y sus permisos |
| `auth/areas/`, `categories/` | Catálogos y selectores de formularios |
| `reports/` | Listado remoto, filtros, detalles y creación offline con foto |
| `reports/{id}/assign/` | Asignar responsable, para roles de gestión |
| `reports/{id}/close/` | Cerrar con acción correctiva, para roles de gestión |
| `reports/{id}/change-status/` | Estado y comentario, para roles de gestión |
| `iperc/matrices/`, `iperc/entries/` | Matrices versionadas y evaluación de riesgos |
| `epp/items/`, `epp/deliveries/` | Inventario, entregas y confirmación de recepción |
| `inspections/schedules/` | Programaciones y edición de checklist |
| `inspections/schedules/{id}/generate-next/` | Generar la siguiente inspección |
| `inspections/`, `inspections/{id}/complete/` | Inspecciones y revisión de cada punto |
| `experiments/` | Gestión por clave, no por ID |
| `experiments/my-variant/` | Formulario A/B y consulta de la variante asignada |
| `experiments/{key}/results/` | Resultados, reportes diarios y comparación de grupos |
| `metrics/mttr/`, `metrics/reports-summary/`, `metrics/inspection-compliance/` | Indicadores; periodo configurable donde lo admite el API |

Los diez recursos tienen listado paginado, detalle, creación, edición y eliminación con
confirmación. El transporte admite GET/POST/PUT/PATCH/DELETE para sus rutas; las pantallas
usan PUT para edición completa de los campos del formulario y PATCH para perfil y
confirmación de EPP. Los campos calculados y de solo lectura no se envían al guardar.
Los reportes se crean mediante multipart y `client_uuid`. El detalle muestra la foto,
la bitácora y los datos calculados por el servidor.

Las raíces de los routers, OpenAPI, Swagger y Django Admin son rutas de descubrimiento,
documentación y administración web, y no son módulos de negocio nativos. Los archivos
`/media/` se visualizan desde la URL de la foto que devuelve el API.

## Contratos y limitaciones del backend

- No existe un endpoint de usuarios ni de empresas en el inventario. Para trabajador,
  responsable, aprobador y empresa se solicita el ID explícitamente; las relaciones con
  áreas, categorías, artículos, matrices, reportes y programaciones usan selectores.
- Las listas visibles cargan 20 registros y ofrecen **Cargar más**. Los selectores cargan
  todas las páginas; `next` determina si hay otra página, pero no se sigue su host.
- Los permisos definitivos los aplica el backend. Las tres acciones de reportes se
  muestran para SUPERVISOR, COMITE y ADMIN. Un 403 se muestra como falta de permisos.
- Los checklists creados en el móvil son listas de textos. Al completar también se
  reconocen objetos con `id` y `label`, `text` o `question`; se envía un mapa de respuestas
  booleanas. Los checklists estructurados existentes se conservan si no se editan.
- No hay un mecanismo de conflicto/versionado para ediciones simultáneas en este API.

## Sesión y reportes offline

Los tokens y el usuario se guardan juntos. La renovación de tokens se serializa y persiste
el refresh rotado. Un refresh rechazado cierra la sesión y limpia la navegación; una
interrupción de red conserva la sesión. La creación de reportes se guarda en Room antes
de iniciar WorkManager. Las fotos nuevas permanecen en `filesDir/reportes`.

La cola está separada por usuario. Los rechazos de validación permanecen visibles y no
se reintentan automáticamente; el botón **Reintentar envíos** permite intentarlo de nuevo.
Los fallos de conexión, 429 y 5xx conservan el reintento. Un 401 espera el próximo inicio
de sesión o un reintento manual. Los reportes anteriores a la migración de Room no tenían
usuario: se conservan y la app pide confirmar su pertenencia antes de recuperarlos.

## Configuración y validación manual

1. Seleccionar **Gradle JDK 17** en Android Studio. El proyecto usa Gradle 8.11.1 y el plugin
   de Compose correspondiente a Kotlin 2.0.21.
2. Instalar Android SDK 35 y sincronizar dependencias. Con Gradle disponible en PATH:
   `gradle :app:assembleDebug --no-daemon`.
3. Iniciar el backend y aplicar sus migraciones. La URL por defecto es
   `http://10.0.2.2:8000/api/v1/`. Para un celular, definir
   `apiBaseUrl=http://<IP_REAL>:8000/api/v1/` en las propiedades de Gradle o pasar
   `-PapiBaseUrl=http://<IP_REAL>:8000/api/v1/`. Incluir esa IP en `ALLOWED_HOSTS`.
4. Debug permite HTTP. Release exige HTTPS por la configuración de seguridad de red;
   proporcionar la URL de producción con `apiBaseUrl` al compilar release.
5. En un backend de desarrollo, recorrer creación → listado → detalle → edición →
   eliminación en cada módulo. Probar más de 20 registros, filtros sin resultados,
   relaciones opcionales en blanco, errores de validación y reintento sin conexión.
6. Con un usuario de gestión, asignar y cerrar un reporte; revisar la bitácora. Con un
   operario, comprobar que esas acciones no aparecen. Confirmar una entrega EPP.
7. Generar una inspección, contestar todos los puntos y completarla. Revisar los
   indicadores y cambiar su periodo. Abrir los resultados de un experimento por su clave.
8. Crear un reporte sin conexión, restablecer la red y actualizar el listado. Verificar
   que se sube una vez, con foto y fecha del hallazgo. Cerrar sesión con pendientes e
   ingresar con otra cuenta: no deben aparecer ni enviarse con ese otro usuario.
9. Comprobar la renovación con un access vencido y refresh vigente, y el retorno al
   login cuando el refresh ya no sea válido. Revisar pantallas en tamaños pequeños,
   con teclado visible, tema oscuro y rotación.

No se añadieron pruebas unitarias. En el entorno de edición se verificaron sintaxis Kotlin,
compilación aislada de DTOs/catálogo y correspondencia con serializers. La compilación
Android, la inspección visual y el recorrido real quedan pendientes: Gradle no pudo
abrir su socket en el entorno restringido, faltan dependencias locales y no fue posible
conectar con `localhost:8000`.
