# LUNARU — Control Financiero (SaaS)

App Android de gestión financiera y de citas para negocios (salones/estética). Construida en Kotlin + Jetpack Compose, con backend en Firebase (Auth + Firestore).

> Nota: el proyecto fue migrado desde una plantilla de AI Studio; este README refleja el estado actual del código tras la remediación de auditoría (seguridad, arquitectura, datos, calidad).

## Funcionalidades

- **Dashboard**: balance mensual, ingresos/egresos, desglose por método de pago, comisiones de personal.
- **Citas**: calendario mensual, línea de tiempo por día, duración automática según los servicios y recordatorios locales con alarmas exactas + WhatsApp.
- **Widget de agenda**: calendario del mes en la pantalla de inicio, con un punto solo en los días que tienen citas y el detalle del día (hora, clienta, servicio y colaboradora).
- **Temas**: 7 acentos visuales (Esmeralda, Rosa, Lavanda, Coral, Aqua, Dorado y Vino) sincronizados por negocio.
- **Historial**: transacciones con filtros por tipo/empleado/método de pago/fecha y búsqueda.
- **Caja** (dentro del menú **Más**): arqueo diario del efectivo, cierre con conteo, notas y diferencia;
  vistas de día, semana (lunes a domingo) y mes, con aviso de días sin cierre o con diferencia y acceso a
  meses anteriores.
- **Gestión**: personal, clientes, servicios, métodos de pago, categorías de gasto, notificaciones.
- **Multi-tenant SaaS**: cada negocio ve solo sus datos (`negocios/{uid}/...`), con control de licencia.
- **Modo admin (revisión)**: al entrar con una cuenta administradora se muestra una pantalla para elegir
  el negocio a revisar; el acceso es **solo lectura** y se puede volver al selector desde el Dashboard
  o el Panel de Gestión **sin cerrar sesión**.

## Stack

- Kotlin 2.1, Jetpack Compose (Material 3), Navigation Compose
- Firebase Auth (email/password) + Cloud Firestore
- AlarmManager para recordatorios exactos (WorkManager solo para compatibilidad con recordatorios viejos)
- Hilt-free DI ligera vía `AppContainer` en la `Application`

## Requisitos

- Android Studio (Hedgehog o superior)
- JDK 21 (recomendado). Con JDK 25 el lint de AGP 8.7.2 falla al inicializar su entorno UAST.
- Proyecto Firebase propio (ver abajo)

## Configuración

1. Abre el proyecto en Android Studio y deja que sincronice Gradle.
2. Crea un archivo `.env` en la raíz del proyecto (usa `.env.example` como plantilla):
   - `ADM_PHONE`: WhatsApp del administrador en formato internacional sin `+` (ej. `593960693442`).
3. Conecta tu proyecto de Firebase:
   - Coloca tu `google-services.json` en `app/`.
   - Activa **Email/Password** en Firebase Auth.
   - Crea la base de Firestore y despliega las reglas de `firestore.rules`.
4. Ejecuta la app en un emulador o dispositivo físico.

## Seguridad (importante antes de producción)

- **Firestore**: las reglas de `firestore.rules` son la primera línea de defensa. Despliégalas con el CLI:
  ```bash
  firebase deploy --only firestore:rules
  ```
- **Admin**: el rol se controla con la colección `admins/{uid}` (crea el doc desde la consola). La app
  lo detecta al iniciar sesión y entra en **modo revisión**: pantalla de selección de negocios
  (`AdminNegocioSelectorScreen`), lectura de cualquier tenant y escritura bloqueada en la UI de revisión.
  La app Android de administración (`LUNARU ADMIN`) sí puede gestionar licencias, planes y montos
  mensuales con las reglas desplegadas. Para cambiar de negocio se usa el botón "Cambiar negocio" del
  Dashboard / Panel de Gestión; la sesión sigue viva, no hace falta volver a entrar.
- **App Check**: actívalo en la consola de Firebase para restringir qué clientes pueden llamar a tus APIs de Firebase.
- **Backup**: `allowBackup="false"` y las reglas de extracción (`backup_rules.xml`, `data_extraction_rules.xml`) excluyen datos sensibles.

## Caja (arqueo y cierres)

> Guía rápida para el equipo: [Markdown](docs/GUIA-CAJA.md) · [PDF](docs/GUIA-CAJA.pdf)
> Versión de referencia (sin el guion de capacitación): [Markdown](docs/GUIA-CAJA-REFERENCIA.md) · [PDF](docs/GUIA-CAJA-REFERENCIA.pdf)

- La barra inferior tiene **Inicio · Citas · Historial · Más**. El botón **Más (☰)** abre **Caja** y
  **Opciones** (la pantalla de Gestión) y queda lista para nuevas secciones.
- El arqueo compara **solo efectivo**. Transferencias, tarjeta y otros métodos se muestran en el desglose
  como referencia. Los métodos que cuentan como efectivo se marcan con la **estrella** en
  **Opciones → Pagos** (por defecto, `Efectivo`).
- Fórmula del cierre:
  `Esperado = fondo inicial + ingresos en efectivo − egresos en efectivo`.
  La diferencia es `contado − esperado`: cuadra, sobra o falta.
- Se guarda **un cierre por día** en `negocios/{uid}/cierres/{yyyy-MM-dd}` con un resumen congelado del
  día (totales, efectivo, conteo, diferencia, notas y fecha de cierre).
- Si después del cierre se agrega o borra un movimiento, la app marca el cierre como **desactualizado** y
  permite **reabrirlo** para volver a cerrar. Reabrir elimina el documento de cierre de ese día.
- La vista **Mes** no borra ni reinicia datos: solo muestra el consolidado del mes elegido. Se puede volver
  a meses anteriores con las flechas o tocando el título.
- Las reglas nuevas de `cierres` deben desplegarse antes de usar la función:
  ```bash
  firebase deploy --only firestore:rules
  ```

## Temas y widget

- **Opciones → Temas** permite elegir modo claro/oscuro/sistema y el color de acento del negocio.
- El acento se guarda como `themeAccent` en `negocios/{uid}/configuracion/notificaciones`; se sincroniza
  en tiempo real con los demás dispositivos del negocio y también se aplica al widget.
- Valores válidos: `EMERALD`, `ROSE`, `LAVENDER`, `CORAL`, `AQUA`, `GOLD`, `WINE`.
- El widget **Agenda Lunaru** se agrega desde el botón **Agregar widget** en la pantalla de Citas (Android 8+)
  o desde el menú de widgets del escritorio. Muestra el mes con puntos solo en días con citas y el detalle
  del día seleccionado.
- Las reglas nuevas validan el campo `themeAccent`. Después de actualizar el proyecto, desplegarlas:
  ```bash
  firebase deploy --only firestore:rules
  ```

## Compilar

```bash
./gradlew assembleDebug      # debug
./gradlew assembleRelease    # release (requiere keystore configurado)
./gradlew test               # unit tests
./gradlew lint               # análisis estático
```

### Firma del release

El release se firma con la keystore indicada en `keystore.properties` (en la raíz, ignorado por git):

```properties
storeFile=/ruta/a/lunaru_key.jks
storePassword=...
keyAlias=lunaru_alias
keyPassword=...
```

Si el archivo no existe, también se aceptan las variables de entorno `KEYSTORE_PATH`, `STORE_PASSWORD`,
`KEY_ALIAS` y `KEY_PASSWORD`.

> **Nunca cambies de keystore.** Las actualizaciones in-app solo se instalan sobre un APK firmado con la
> misma llave; si cambias, el teléfono rechazará la instalación (habría que desinstalar y perder datos).

> Los builds deben usar **JDK 21** (el lint funciona; con JDK 25 el lint de AGP 8.7.2 falla). Si tu terminal
> usa un JRE del sistema sin `javac`, exporta `JAVA_HOME` a un JDK 21 (en esta máquina:
> `/home/pablo/.jdks/jbr-21.0.11`, ya configurado en `~/.zshrc`).

## Actualizaciones in-app (obligatorias)

La app consulta GitHub Releases al abrirse y, si detecta una versión con `versionCode` mayor, muestra un
diálogo **bloqueante** (no se puede posponer) que descarga e instala el nuevo APK. Si no hay internet o el
repo no está configurado, **no** bloquea la app.

- Repo hospedador: `updateRepo` en `gradle.properties` (por defecto `Pablooo237/Lunaru`, debe ser **público**).
- Publicar una versión nueva:

  ```bash
  ./scripts/release.sh <versionCode> <versionName> "notas"
  # ejemplo:
  ./scripts/release.sh 2 1.1 "Corrección de comisiones"
  ```

- **Reglas del tag** (importante):
  - El tag del release es el `versionCode` y debe ser un **entero**: `1`, `2`, `3`…
  - **No** uses tags como `1.1` ni `1.0.1`: el updater no los reconoce y la actualización no saltaría.
  - El `versionName` visible (ej. `1.1`) se pasa como segundo argumento; no afecta la detección.
  - Cada release debe adjuntar el `.apk` y **no** marcarse como *pre-release*.
  - El `versionCode` debe ser mayor que el instalado para que aparezca la actualización.
- El script publica con `gh`; si no está disponible, compila el APK e imprime los pasos para subirlo por la web.
- **Publica siempre con el script** (o adjunta el APK de `app/build/outputs/apk/release/app-release.apk`).
  **No** uses el APK que Android Studio deja en `app/release/`: suele ser viejo y con la versión equivocada.
  El script ahora **verifica** la versión del APK y aborta si no coincide con el tag/versionName pedidos.

## Estructura

```
app/src/main/java/com/lunaru/controlfinanciero/
├── MainActivity.kt            # Activity única (Compose)
├── ControlFinancieroApp.kt    # Application + AppContainer (DI)
├── AppContainer.kt            # Contenedor de dependencias
├── data/
│   ├── Models.kt              # Modelos de Firestore
│   ├── Money.kt               # Auxiliar de cálculo monetario
│   ├── DateKeys.kt            # Claves de día/semana/mes para Caja
│   ├── Caja.kt                # Cálculos puros de arqueo, cierres y estados
│   └── SaaSRepository.kt      # Acceso a Firestore (suspend + listeners)
├── viewmodel/
│   └── SaaSViewModel.kt       # Estado de UI + operaciones
├── notification/              # WorkManager + scheduler de recordatorios
└── ui/
    ├── components/            # Composables compartidos (incluye MasMenuSheet)
    ├── screens/               # Pantallas (dashboard, citas, historial, caja, gestión, tabs)
    └── theme/                 # Tema Compose
```

## Pasos pendientes (manuales)

- [ ] Desplegar `firestore.rules` con Firebase CLI (obligatorio para que el admin pueda listar negocios y para guardar cierres de caja).
- [ ] Revisar en **Opciones → Pagos** que el método `Efectivo` (o los que correspondan) estén marcados con la estrella.
- [ ] Crear documento de administrador en `admins/{uid}`.
- [ ] Activar App Check en la consola de Firebase.
- [ ] Verificar en emulador + dispositivo físico antes de publicar.
