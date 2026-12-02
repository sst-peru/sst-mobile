# Pruebas de SST Mobile

Esta carpeta contiene **6 pruebas unitarias y 1 prueba funcional automatizada de UI**.
Gradle reconoce `test/unit` como fuentes de `test` y `test/functional` como fuentes de
`androidTest` del módulo `app`. Las pruebas anteriores en `app/src/test` se conservan.

| Tipo | Archivo | Comportamiento verificado |
| --- | --- | --- |
| Unitaria 1 | `unit/OperatorPermissionsTest.kt` | El operario solo crea reportes; no edita ni elimina registros de gestión. |
| Unitaria 2 | `unit/DeliveryOwnershipTest.kt` | Solo puede confirmar entregas EPP que le pertenecen. |
| Unitaria 3 | `unit/QuickReportValidationTest.kt` | El reporte rápido admite campos opcionales vacíos, sin catálogos ni GPS. |
| Unitaria 4 | `unit/LongReportValidationTest.kt` | El reporte largo exige área, categoría y descripción. |
| Unitaria 5 | `unit/ProfileValidationTest.kt` | Correo y DNI inválidos producen errores; corregirlos permite validar. |
| Unitaria 6 | `unit/US43RoleMenuTest.kt` | US43: el inicio del operario solo ofrece reportes, EPP y consultas, sin módulos de gestión. |
| Funcional | `functional/ProfileFormFunctionalTest.kt` | Escribir datos inválidos en el editor real de perfil, guardar, ver errores, corregir y comprobar un único envío válido. |

El análisis del informe y la historia vinculada a la nueva prueba están en
[USER_STORIES.md](USER_STORIES.md).

## Ejecutar desde Android Studio

1. Sincroniza Gradle y configura **Gradle JDK 17**.
2. Abre un archivo de prueba y pulsa **▶** junto al método o a la clase.
3. Las seis unitarias corren en la JVM, sin dispositivo ni backend.
4. La funcional requiere un emulador o celular Android API 26+ seleccionado. Prueba
   `FormEditor` con las definiciones reales de usuario, correo y DNI del perfil;
   captura el envío en memoria. No inicia sesión, modifica cuentas ni llama al API.

El botón **▶ Run 'app'** ejecuta la aplicación; para correr las pruebas usa el botón
junto a la clase de prueba o los comandos siguientes.

## Ejecutar desde terminal

Con JDK 17 y Gradle 8.11.1 disponibles en el entorno (el repositorio no incluye `gradlew`):

```sh
# Solo las seis unitarias de esta carpeta.
gradle :app:testDebugUnitTest --tests 'pe.sst.app.requested.unit.*'

# Compilar la prueba funcional sin iniciar un dispositivo.
gradle :app:assembleDebugAndroidTest

# Ejecutar la funcional en un dispositivo conectado.
gradle :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=pe.sst.app.requested.functional.ProfileFormFunctionalTest
```

Informes: `app/build/reports/tests/testDebugUnitTest/index.html` para las unitarias y
`app/build/reports/androidTests/connected/debug/index.html` tras ejecutar la funcional.
La funcional comprueba el flujo de UI y validación local del formulario, no la persistencia
remota ni el recorrido completo de inicio de sesión.
