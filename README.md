# LUNARU — Control Financiero (SaaS)

App Android de gestión financiera y de citas para negocios (salones/estética). Construida en Kotlin + Jetpack Compose, con backend en Firebase (Auth + Firestore).

> Nota: el proyecto fue migrado desde una plantilla de AI Studio; este README refleja el estado actual del código tras la remediación de auditoría (seguridad, arquitectura, datos, calidad).

## Funcionalidades

- **Dashboard**: balance mensual, ingresos/egresos, desglose por método de pago, comisiones de personal.
- **Citas**: calendario mensual, línea de tiempo por día, recordatorios por WhatsApp + notificación local (WorkManager).
- **Historial**: transacciones con filtros por tipo/empleado/método de pago/fecha y búsqueda.
- **Gestión**: personal, clientes, servicios, métodos de pago, categorías de gasto, notificaciones.
- **Multi-tenant SaaS**: cada negocio ve solo sus datos (`negocios/{uid}/...`), con control de licencia.

## Stack

- Kotlin 2.1, Jetpack Compose (Material 3), Navigation Compose
- Firebase Auth (email/password) + Cloud Firestore
- WorkManager para recordatorios diferidos
- Hilt-free DI ligera vía `AppContainer` en la `Application`

## Requisitos

- Android Studio (Hedgehog o superior)
- JDK 17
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
- **Admin**: el rol de administrador se controla con la colección `admins/{uid}`. Crea un documento en `admins` con el `uid` del administrador para darle privilegios (p.ej. crear/editar negocios).
- **App Check**: actívalo en la consola de Firebase para restringir qué clientes pueden llamar a tus APIs de Firebase.
- **Backup**: `allowBackup="false"` y las reglas de extracción (`backup_rules.xml`, `data_extraction_rules.xml`) excluyen datos sensibles.

## Compilar

```bash
./gradlew assembleDebug      # debug
./gradlew assembleRelease    # release (requiere keystore configurado)
./gradlew test               # unit tests
./gradlew lint               # análisis estático
```

## Estructura

```
app/src/main/java/com/lunaru/controlfinanciero/
├── MainActivity.kt            # Activity única (Compose)
├── ControlFinancieroApp.kt    # Application + AppContainer (DI)
├── AppContainer.kt            # Contenedor de dependencias
├── data/
│   ├── Models.kt              # Modelos de Firestore
│   ├── Money.kt               # Auxiliar de cálculo monetario
│   └── SaaSRepository.kt      # Acceso a Firestore (suspend + listeners)
├── viewmodel/
│   └── SaaSViewModel.kt       # Estado de UI + operaciones
├── notification/              # WorkManager + scheduler de recordatorios
└── ui/
    ├── components/            # Composables compartidos
    ├── screens/               # Pantallas (dashboard, citas, historial, gestión, tabs)
    └── theme/                 # Tema Compose
```

## Pasos pendientes (manuales)

- [ ] Desplegar `firestore.rules` con Firebase CLI.
- [ ] Crear documento de administrador en `admins/{uid}`.
- [ ] Activar App Check en la consola de Firebase.
- [ ] Verificar en emulador + dispositivo físico antes de publicar.
