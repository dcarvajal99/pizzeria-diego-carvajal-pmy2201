# PizzeriaApp — Semana 06

PMY2201 — Desarrollo de APP Móviles I — Actividad sumativa "Avanzando hacia Android Studio".

Continuación de la `PizzeriaApp` de la semana 05, con los mismos módulos Gradle (`app`, `ui`, `datos` y `utilidades`). Esta semana se agregaron **animaciones Fade In/Out** con `AnimatedVisibility`, un **menú desplegable** con `DropdownMenu` e **indicadores de progreso** con mensajes ("Cargando datos...", "Generando resumen..."). Los tres están conectados a las funciones que ya existían: el resumen, el registro de clientes y el de pedidos.

## Abrir y ejecutar

1. En Android Studio usa **File → Open** y elige la carpeta `PizzeriaApp`. Espera a que termine la sincronización de Gradle.
2. Elige un dispositivo virtual (se probó en **Pixel 4**, **Medium Phone** y **Pixel Tablet**, todos con API 37) y presiona **Run ▶** con la configuración `app`.
3. Al abrir la app verás "Cargando datos..." con su avance por etapas. Luego el inicio aparece con un fundido. Desde el menú ☰ de la barra superior puedes ir a Clientes, Productos o Pedidos.

## Dónde se cumple cada paso

| Paso | Implementación |
|---|---|
| 1. Animaciones Fade In/Out | `ui/PantallaPrincipal.kt` y `ui/Animaciones.kt`. Al iniciar, la carga aparece con Fade In y, al terminar, hace Fade Out mientras el inicio entra con Fade In. Al cambiar de sección, la anterior sale con Fade Out y la nueva entra con Fade In. Todo usa `AnimatedVisibility` |
| 2. Menú interactivo | `ui/MenuPrincipal.kt`: `DropdownMenu` abierto desde el botón ☰ de la barra superior, con íconos para Inicio, Clientes, Productos y Pedidos, más "Actualizar resumen" |
| 3. Notificaciones de progreso | `ui/Progreso.kt`: `CircularProgressIndicator` y `LinearProgressIndicator` con mensajes. Se muestran y ocultan según el `Progreso` que publica el `LiveData` del ViewModel |
| 4. Integración | El menú y los accesos rápidos llevan a las pantallas de registro y a los listados. Cada cambio de pantalla se anima. El progreso aparece mientras el módulo `:datos` carga o guarda |
| 5. Pruebas y validación | 36 pruebas unitarias y 15 instrumentadas, ejecutadas en 3 emuladores y en vertical y horizontal (ver *Pruebas y validación*) |
| 6. Entrega | Proyecto, capturas, GIF y video en el ZIP |

## Paso 1: animaciones Fade In/Out

La pantalla principal apila la carga inicial y las cuatro secciones. Cada una está dentro de un `AnimatedVisibility` y solo la visible ocupa la pantalla:

```kotlin
AnimatedVisibility(
    visible = estado.datos != null && opcion == seccion,
    enter = fadeInPantalla,
    exit = fadeOutPantalla,
) { ... }
```

- **Fade In al iniciar.** La carga usa un `MutableTransitionState(false)` para que su fundido corra desde el primer cuadro. Cuando llegan los datos, la carga hace Fade Out y el inicio, Fade In.
- **Fade Out al cambiar de pantalla.** Por ejemplo, al ir del inicio al registro de pedidos con el menú, el inicio se desvanece y pedidos aparece. Lo mismo ocurre con la flecha ← y con el botón Atrás del sistema (`BackHandler`).
- **Tiempos** (en `Animaciones.kt`, un solo lugar para toda la app). Se usa el patrón *fade through* de Material:

  | Animación | Duración | Curva |
  |---|---|---|
  | Fade Out de la pantalla que sale | 180 ms | `LinearOutSlowInEasing`: se va rápido al principio |
  | Fade In de la pantalla que entra | 380 ms, tras 120 ms de espera | `LinearOutSlowInEasing` |
  | Cambio de pantalla completo | 500 ms | — |

  Cuando la pantalla nueva empieza a aparecer, la anterior ya perdió cerca del 90 % de su opacidad, así los textos de ambas no se mezclan.
- **Otras transiciones con el mismo tiempo.** Cambian con fundido el título de la barra, la flecha ←, los números del resumen (`AnimatedContent`), el aviso de progreso y los clientes y pedidos nuevos de las listas (`animateItem`).
- **Rendimiento y ciclo de vida.** Cada sección guarda su estado con `rememberSaveableStateHolder`: el formulario a medio llenar y el desplazamiento se mantienen al volver a ella. La sección actual se guarda con `rememberSaveable` y el ViewModel conserva los datos al rotar. Por eso la app no recarga ni repite animaciones de inicio.

## Paso 2: menú interactivo

- Botón ☰ en la barra superior, con descripción "Abrir menú" para lectores de pantalla.
- `DropdownMenu` con un `DropdownMenuItem` por sección: ícono (casa, personas, pizza, boleta), título y una descripción breve.
- La sección actual aparece resaltada, con ✓ y marcada como seleccionada para la accesibilidad.
- Separador y "Actualizar resumen" (ícono ⟳). Se deshabilita mientras hay una operación en curso.
- El menú aparece (con fundido) cuando hay datos: antes no hay secciones que mostrar.
- En el inicio, tres **accesos rápidos** llevan a las mismas secciones. En pantallas anchas (tablet u horizontal) se ponen en fila y el contenido se centra con un ancho máximo de 640 dp.

## Paso 3: notificaciones de progreso

El ViewModel publica en su `LiveData` un `Progreso(titulo, detalle, fraccion)`. La pantalla muestra u oculta el indicador según ese valor:

| Cuándo | Indicador | Mensaje |
|---|---|---|
| Al abrir la app | Pantalla de carga: círculo + barra **determinada** | "Cargando datos..." y "Paso 2 de 4 · Leyendo la carta" |
| Menú → Actualizar resumen, o ⟳ en el resumen | Aviso bajo la barra superior + barra determinada | "Generando resumen..." y "Paso 3 de 4 · Leyendo pedidos" |
| Registrar cliente | Aviso + barra **indeterminada** | "Registrando cliente..." |
| Registrar pedido | Aviso + barra indeterminada | "Registrando pedido..." |

- El módulo `:datos` carga por etapas (`RepositorioPizzeria.cargarDatos()`, un `Flow<Carga>` que se ejecuta fuera del hilo principal). Así la barra muestra el avance real: clientes, carta, pedidos y resumen.
- Mientras hay progreso, los botones se deshabilitan y no se puede iniciar otra operación. Al terminar, el aviso se va con un fundido (conserva su texto mientras desaparece) y una Snackbar confirma el resultado.
- **Latencia simulada.** Los datos están en memoria y responderían al instante. Para que el progreso se vea como con una base de datos real, el repositorio espera 450 ms por etapa (`LATENCIA_SIMULADA`). Las pruebas usan 0 ms o tiempo virtual.

## Paso 4: integración

1. El menú (o un acceso rápido) cambia la sección: Fade Out de la actual y Fade In de la nueva.
2. En **Clientes** o **Pedidos**, el botón *Registrar* llama al `PizzeriaViewModel`. Este publica el progreso, llama al módulo `:datos` con coroutines y publica los datos nuevos y el mensaje.
3. La lista suma el registro con un fundido, la Snackbar lo confirma y el resumen del inicio queda actualizado al volver.
4. "Actualizar resumen" vuelve a cargar desde `:datos` con "Generando resumen..." y avisa "Resumen actualizado.".

## Pruebas y validación (Paso 5)

### Pruebas automáticas

- **Unitarias (36):** `./gradlew test`
  - `:utilidades` (8): validaciones, formato y `Resultado`.
  - `:datos` (14): lógica de las semanas anteriores y el repositorio. Esta semana se agregó la carga por etapas: emite las 4 etapas en orden y espera la latencia en tiempo virtual.
  - `:ui` (14): el ViewModel publica "Cargando datos...", "Generando resumen...", "Registrando cliente..." y "Registrando pedido..." con su avance y los quita al terminar. Además, no inicia otra operación mientras hay progreso y descarta los avisos ya vistos.
- **Instrumentadas (15)**, en el emulador: `./gradlew connectedDebugAndroidTest`
  - `IndicadoresYAnimacionesTest` (5): a la pantalla se le entregan estados controlados y se maneja el reloj de Compose.
    - La carga muestra su mensaje, su etapa y su avance (barra al 50 %).
    - A mitad de la transición conviven la carga que se desvanece y el inicio que aparece; al terminar solo queda el inicio.
    - El aviso aparece durante una operación, deshabilita los botones y conserva su texto mientras se desvanece.
  - `PantallaPrincipalTest` (10): la app real, de punta a punta.
    - Abre con la carga y termina en el resumen.
    - El menú muestra las secciones y marca la actual.
    - Navegación a Pedidos con el reloj detenido: a la mitad del Fade Out existen las dos secciones; terminado, solo Pedidos.
    - La flecha ← y el botón Atrás del sistema vuelven al inicio.
    - Registrar un cliente o un pedido actualiza el inicio.
    - "Actualizar resumen" termina con su aviso.
    - Recrear la actividad (como al rotar) conserva la sección, no recarga y no repite avisos.
    - Validación del correo y cierre del teclado.

### Dispositivos

| Emulador | Pantalla | Resultado |
|---|---|---|
| Pixel 4, API 37 | 1080 × 2280, 440 dpi | 15/15 con la versión final. Revisión manual en vertical y horizontal: carga, menú, fundidos, registros, generar resumen y giro. Las capturas 01 a 13 y el video son de este emulador |
| Medium Phone, API 37 | 1080 × 2400, 420 dpi | 15/15 con la versión final |
| Pixel Tablet, API 37 (horizontal) | 2560 × 1600, 320 dpi | 15/15 con la versión final. El contenido queda centrado (máx. 640 dp) y los accesos rápidos van en fila (capturas 14 y 15) |

Las pruebas se ejecutaron con los APK de `assembleDebug` y `assembleDebugAndroidTest`, usando `adb shell am instrument` (equivale a `connectedDebugAndroidTest`).

### Problemas encontrados y ajustes

| Se observó | Causa | Ajuste |
|---|---|---|
| A mitad del cambio de pantalla se mezclaban los textos de ambas secciones | El Fade Out (200 ms, curva lenta al inicio) y el Fade In (desde los 100 ms) se superponían demasiado | Fade Out de 180 ms que baja rápido, y Fade In desde los 120 ms. Verificado cuadro a cuadro con las animaciones del emulador a 1/5 de velocidad |
| Al abrir la app casi no se veía "Cargando datos..." | La carga partía al crear el ViewModel, durante la pantalla de bienvenida del sistema (~1,5 s en debug) | La carga parte cuando la pantalla ya se muestra (`cargarDatosIniciales()`) y no se repite al rotar |
| Al girar el teléfono reaparecía el último aviso | El mensaje seguía en el estado y la pantalla recreada lo volvía a mostrar | La pantalla avisa al ViewModel cuando cerró la Snackbar (`mensajeMostrado(id)`) y este lo descarta |
| Tres pruebas instrumentadas fallaban según la velocidad del emulador | Mientras la prueba avanzaba la animación de entrada, pasaban los 450 ms reales de latencia y el aviso ya se había ido | Los indicadores se prueban con estados controlados (deterministas) y las pruebas de punta a punta revisan el resultado final |
| En la tablet, los tres accesos rápidos en fila cortaban sus textos en 2 y 3 líneas | Con el ancho máximo de 640 dp, cada tarjeta con ícono, texto y flecha quedaba de unos 200 dp | En pantallas anchas los accesos son tarjetas verticales (ícono arriba) de igual altura; en teléfonos siguen en lista |
| En el Medium Phone recién encendido fallaron 2 pruebas que usan el botón Atrás | Un diálogo del sistema ("Digital Wellbeing / System UI no responde", propio del primer arranque del emulador) tenía el foco, y Espresso no puede enviar la tecla Atrás | No es un error de la app: se cerró el diálogo y, con el sistema estable, pasaron las 15 |

## Estructura

```
PizzeriaApp/
├── settings.gradle.kts      include(":app", ":ui", ":datos", ":utilidades")
├── app/                     MainActivity + pruebas instrumentadas
├── ui/                      Compose, tema y PizzeriaViewModel (LiveData)
│   ├── PantallaPrincipal.kt   Scaffold, barra superior, secciones con AnimatedVisibility
│   ├── Animaciones.kt         Duraciones y transiciones Fade In/Out
│   ├── Navegacion.kt          Secciones (título, descripción e ícono)
│   ├── MenuPrincipal.kt       DropdownMenu
│   ├── Progreso.kt            Pantalla de carga y aviso de progreso
│   ├── Secciones.kt           Inicio, Clientes, Productos y Pedidos
│   ├── Formularios.kt         Registro de cliente y de pedido
│   └── Componentes.kt         Tarjetas de cliente, producto y pedido
├── datos/                   Kotlin puro: modelo, lógica y RepositorioPizzeria (carga por etapas con Flow)
└── utilidades/              Kotlin puro: validaciones, formato y Resultado
```

Dependencias nuevas en `:ui`: `material-icons-extended` (íconos del menú, versión del BOM de Compose) y `activity-compose` (`BackHandler`).

## Decisiones y supuestos

- **Navegación con `AnimatedVisibility`.** El enunciado y la pauta piden ese componente, así que las secciones se cambian con un estado (`Seccion`) en vez de Navigation Compose, cuyas transiciones usan otro mecanismo. El botón Atrás se maneja con `BackHandler`.
- **"Notificaciones de progreso"** se entienden como indicadores dentro de la app (`CircularProgressIndicator` y `LinearProgressIndicator`), como indica el Paso 3. No son notificaciones del sistema, que además pedirían permiso al usuario desde Android 13.
- **Caso de negocio.** Se mantiene la pizzería de las semanas anteriores: clientes, productos (la carta) y pedidos.
- **SDK mínimo API 23**, igual que en la semana 05: las bibliotecas actuales de Compose no permiten API 21.

## Capturas y videos

Están en la carpeta `capturas/` del ZIP, tomadas en el emulador. Las láminas y los GIF de animación se armaron con cuadros capturados con las animaciones a 1/5 de velocidad (opción de desarrollador *Escala de duración de animador*), para poder ver el fundido. El video está a velocidad real.

| Archivo | Muestra |
|---|---|
| `01_carga_inicial_progreso.png` | Carga inicial: "Cargando datos...", "Paso 3 de 4 · Leyendo pedidos" y barra de avance |
| `02_animacion_fade_in_al_iniciar.png` | Lámina en 5 cuadros: Fade In de la carga → carga → Fade Out de la carga → Fade In del inicio → inicio |
| `03_inicio_resumen.png` | Inicio: resumen, botón ⟳, accesos rápidos y menú ☰ |
| `04_menu_desplegable.png` | Menú desplegable con íconos, la sección actual marcada y "Actualizar resumen" |
| `05_animacion_fade_out_inicio_a_pedidos.png` | Lámina en 4 cuadros: elegir Pedidos → Fade Out del inicio → Fade In de pedidos → pedidos |
| `06_seccion_pedidos.png` | Sección Pedidos: formulario de nuevo pedido y listado |
| `07_progreso_registrando_pedido.png` | Aviso "Registrando pedido..." con el botón deshabilitado |
| `08_pedido_registrado.png` | Pedido #4 al inicio de la lista y Snackbar de confirmación |
| `09_progreso_generando_resumen.png` | Aviso "Generando resumen...", "Paso 3 de 4 · Leyendo pedidos" y botón ⟳ deshabilitado |
| `10_resumen_actualizado.png` | Resumen con 3 pedidos y Snackbar "Resumen actualizado." |
| `11_seccion_clientes.png` | Sección Clientes: formulario y listado |
| `12_seccion_productos.png` | Sección Productos: carta agrupada por categoría |
| `13_horizontal_pedidos_conserva_estado.png` | Pedidos en horizontal tras girar: se conservan la sección y el producto elegido, el contenido queda centrado y no se repiten avisos |
| `14_tablet_inicio.png` | Tablet: inicio centrado y accesos rápidos en fila |
| `15_tablet_menu.png` | Tablet: menú desplegable abierto |
| `animacion_inicio.gif`, `animacion_navegacion.gif` | Los mismos fundidos, animados |
| `video_demo_animaciones_menu_progreso.mp4` | Video de 26 s a velocidad real: carga, menú, fundidos, registro de un pedido, generar resumen y navegación |
