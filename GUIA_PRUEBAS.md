# EventoITCH — Guía de pruebas completa

Marca cada casilla al terminar. **"Debe…"** es el resultado correcto; si sale otra cosa, anótala.

> Las fechas de esta guía son para hoy **martes 1 de diciembre de 2026**. El script calcula las fechas solo:
> **"Plática de Bienvenida"** y **"Taller de Robótica"** siempre quedan **hoy** (07:00–20:00), "Semana de Ingeniería" el
> **próximo lunes a miércoles**, "Muestra de Danza" el **próximo jueves** y "Torneo de Básquetbol" el **próximo sábado** (día habilitado).

### Códigos QR de hoy (ya vienen en el script)

| Evento de hoy | Participante | Código QR | Estado al cargar el script |
|---|---|---|---|
| Plática de Bienvenida | Carlos Pérez (estudiante) | `QR-BIENV-CARLOS` | sin entrada |
| Plática de Bienvenida | Fernanda Ríos (estudiante) | `QR-BIENV-FERNANDA` | sin entrada |
| Plática de Bienvenida | Luis Hernández (estudiante) | `QR-BIENV-LUIS` | sin entrada |
| Plática de Bienvenida | Ricardo Salgado (invitado) | `QR-BIENV-RICARDO` | sin entrada |
| Plática de Bienvenida | Ana López (estudiante) | `QR-BIENV-ANA` | **ya entró hoy 07:05** |
| Taller de Robótica | Jorge Martínez (estudiante) | `QR-ROBOT-JORGE` | sin entrada |
| Taller de Robótica | Patricia Morales (docente) | `QR-ROBOT-PATRICIA` | sin entrada |
| Taller de Robótica | María García (estudiante) | `QR-ROBOT-MARIA` | **ya entró hoy 07:05** |
| Conferencia (otro evento) | Ana López | `QR-CONF-ANA` | sirve para probar el rechazo |

El código se escribe o pega en el campo del QR de Asistencia. Un lector de códigos (USB o app del celular que "teclea") también funciona, porque escribe el código en ese campo. La imagen del QR la dibuja la app al abrir **Ver QR**.

---

## 0. Preparación (una sola vez)

- [ ] En MySQL Workbench: **File → Open SQL Script** → `bd/tspproyecto.sql` → rayo ⚡ (Execute all).
      Debe mostrar al final: tipo_usuario 5, usuario 10, autenticacion 10, espacios 3, eventos 9, agenda 9, inscripcion 25, asistencia 22, clima 2, solicitud 5.
- [ ] En STS: clic derecho al proyecto → **Refresh** → **Maven → Update Project** → **Project → Clean**.
- [ ] Arranca la app y abre **http://localhost:9091**

### Cuentas

| Perfil | Usuario | Contraseña |
|---|---|---|
| Administrador | `admin` | `admin123` |
| Organizador | `organizador` | `org123` |
| Docente | `MOPP800101AB1` | `docente123` |
| Estudiante (Ana) | `22520101` | `alumno123` |
| Estudiante (Carlos) | `25520201` | `alumno123` |
| Invitado | `SAGR750505XY2` | `invitado123` |

Para cambiar de cuenta usa el botón **Salir** (arriba a la derecha).

---

## 1. Sin iniciar sesión

- [ ] Abre `http://localhost:9091/` → debe mostrar **"Próximos eventos"** con tarjetas (Plática y Robótica de hoy, Semana, Danza, Torneo). **No** hay buscador.
- [ ] **No** deben aparecer el Taller ni la Conferencia (ya pasaron).
- [ ] El menú solo tiene **Inicio** e **Ingresar**.
- [ ] Escribe en la barra `http://localhost:9091/evento/listarevento` → debe mandarte al **login**.
- [ ] Entra con `admin` / `contraseña-mala` → debe decir **"Usuario o contraseña incorrectos"**.

---

## 2. ADMINISTRADOR (`admin` / `admin123`)

**Menú:** debe tener Eventos, Categorías, Espacios, Agenda, Inscripciones, Asistencia, Clima, Constancias, Reportes, Notificaciones, **Solicitudes** y **Usuarios**. El Inicio es solo la cartelera (sin cuadrícula de botones abajo). Arriba a la derecha, tu usuario y `[ADMINISTRADOR]`.

### 2.1 Usuarios (Módulo 1 y 2)
- [ ] Usuarios → debe listar 10 usuarios. Filtra por tipo **ESTUDIANTE** → 6.
- [ ] Botón **Tipos de usuario** → debe mostrar los 5 tipos con cuántos usuarios tiene cada uno.
- [ ] **Nuevo usuario**: Pedro / Ramos Vega / ESTUDIANTE / `23520999` / `l23520999@chilpancingo.tecnm.mx` / contraseña `pedro123` (puedes subir foto) → debe guardarse.
- [ ] Repite con el mismo número `23520999` → debe decir **"Ya existe un usuario activo…"**.
- [ ] Da de baja a Pedro (🗑) → desaparece de la lista.
- [ ] Sal y entra con `23520999` / `pedro123` → **no** debe dejarte entrar.
- [ ] Como admin, registra otra vez a Pedro con `23520999` y contraseña `nueva123` → se **reactiva** (estatus 0 → 1). Ahora sí entra con `nueva123`.
- [ ] Intenta dar de baja tu propia cuenta (Administrador del Sistema) → **"No puedes dar de baja tu propia cuenta."**
- [ ] Clic en tu nombre (arriba) → **Mi perfil** → cambia la contraseña con una confirmación distinta → debe marcar error.

### 2.1b Solicitudes (pestaña **Solicitudes**, solo admin)
- [ ] Muestra **4 pendientes** del script: Patricia propone "Concurso de Programación", Ana propone "Torneo de Ajedrez",
      Ricardo pide entrar a "Semana de Ingeniería" y Patricia pide entrar a "Muestra de Danza".
- [ ] **Aprobar** "Torneo de Ajedrez" → se crea el evento (Ana queda como organizadora) y aparece el botón **Programar en Agenda**.
- [ ] **Aprobar** la de Ricardo → queda **INSCRITO** en Semana de Ingeniería con su QR.
- [ ] **Rechazar** la de Patricia con un comentario → pasa a Rechazadas; aprobarla después dice "ya fue rechazada".
- [ ] El organizador **no** ve la pestaña Solicitudes (`/solicitud/lista` → Acceso denegado).

### 2.2 Categorías
- [ ] Crea "Tecnología" → se guarda. Créala otra vez → **"Ya existe una categoría activa…"**.
- [ ] Edita "Cultural" y cámbiale el nombre a "Deportivo" → **"Ya existe otra categoría activa…"**.
- [ ] Elimina "Académico" → **no** debe dejar (está en eventos activos).
- [ ] Elimina "Tecnología" y vuelve a crearla → se reactiva.

### 2.3 Espacios
- [ ] Edita "Sala Audio Visual" y pon capacidad **10** → **"La capacidad (10) es menor que el cupo del evento…"**.
- [ ] Elimina "Sala Audio Visual" → **no** debe dejar (eventos y agendas la usan).
- [ ] Crea un espacio nuevo "Cancha 1", CANCHA, 100, al aire libre **Sí** → se guarda con su foto.

### 2.4 Días habilitados (sábado/domingo)
- [ ] Agenda → **Días habilitados** → debe aparecer el próximo sábado (Torneo).
- [ ] Habilita el **domingo 20/12/2026** → se agrega. Intenta habilitar un **lunes** (07/12) → **"…es día hábil; solo hace falta habilitar sábados o domingos."**

### 2.5 Corregir asistencia (solo admin)
- [ ] Asistencia → elige **Taller de Programación** en el historial → cada registro tiene botón ✏️ y 🗑.
- [ ] Edita el de Luis del 10/11 y márcalo **Asistió: Sí** → se guarda.

---

## 3. ORGANIZADOR (`organizador` / `org123`)

**Menú:** igual que el admin **sin** Categorías, Espacios, Solicitudes ni Usuarios.
- [ ] Escribe `http://localhost:9091/usuario/listausuario` → **"Acceso denegado"**.

### 3.1 Eventos (Escenario 1)
- [ ] Eventos → **Nuevo**: el campo Organizador ya viene con tu nombre (Laura Vargas Núñez).
- [ ] "¿Al aire libre?" **no se puede editar**: cambia solo según el espacio que elijas.
- [ ] Crea "Feria de Ciencias", Académico, Sala Audio Visual, cupo 30 → se guarda.
- [ ] Crea otro con el mismo título → **"Ya existe un evento activo…"**.
- [ ] Edita "Plática de Bienvenida" y pon cupo **1** (tiene 5 inscritos) → **"El cupo máximo (1) no puede ser menor que los 5 participantes ya inscritos."**
- [ ] Abre el detalle de cualquier evento → debe tener botón **"Ver clima"**.

### 3.2 Agenda (reglas del pizarrón)
Agenda → **Nueva** para "Feria de Ciencias". Al elegir el evento, el espacio se llena solo (se puede cambiar).
- [ ] Fecha **ayer** → debe rechazar (no se agenda en el pasado).
- [ ] Hora 06:00 a 08:00 → debe rechazar (horario 07:00 a 20:00).
- [ ] Hora 10:00 a 10:15 → debe rechazar (mínimo 30 minutos).
- [ ] **Sábado 05/12** (no habilitado) → debe rechazar.
- [ ] **Hoy** de 10:00 a 12:00 en **Sala Audio Visual** → debe rechazar por **traslape** con la Plática de hoy.
- [ ] Viernes **18/12** a lunes **21/12**, 09:00–13:00, Sala → **se guarda**. La columna Días dice **2** (viernes y lunes; no cuenta sábado ni domingo).
      Si el admin ya habilitó el domingo 20/12 (paso 2.4), dice **3** días.
      *(No uses el fin de semana del 12–13/12: el sábado 12 ya está habilitado para el Torneo y contaría.)*

### 3.3 Inscripciones (Escenario 2)
- [ ] Inscripciones → **Nueva**: ya **no** se escribe nombre ni número de control; se elige al **participante registrado**.
- [ ] Inscribe a **Ana López** en "Semana de Ingeniería" → **"Inscripción confirmada… Código QR generado."**
- [ ] Inscríbela otra vez al mismo evento → **"ya está registrado(a) en este evento"**.
- [ ] Inscríbela también en "Muestra de Danza" (otro evento, sin volver a escribir datos) → se confirma.
- [ ] Inscribe a **Patricia Morales** (docente) y a **Ricardo Salgado** (invitado) en "Muestra de Danza" → el tipo sale DOCENTE / INVITADO solo.
- [ ] Inscribe a alguien en "Taller de Programación" → **"no se encuentra disponible"** (ya terminó).
- [ ] Lista de espera: en el Taller hay 3 inscritos y Jorge **EN_LISTA_ESPERA**. Cancela la inscripción de Luis → Jorge sube a **INSCRITO** automáticamente.
- [ ] Inscripciones → filtra por "Plática de Bienvenida" → botón **Ver QR** de Carlos → se ve la **imagen del QR** y el código `QR-BIENV-CARLOS`.

### 3.4 Asistencia con QR (Escenario 5 y reglas)
Asistencia → paso 1 muestra **los eventos de hoy**: **Plática de Bienvenida** (1 de 5 presentes) y **Taller de Robótica** (1 de 3), los dos **ABIERTA**.
- [ ] Entra a la **Plática** → la lista ya muestra a **Ana** como presente (entró 07:05) y a los demás sin entrada.
- [ ] Escribe `QR-BIENV-CARLOS` en el campo del QR → **"✔ Carlos Pérez Díaz registrado(a) por QR"** y Carlos pasa a presente.
- [ ] Escribe otra vez `QR-BIENV-CARLOS` → **"…ya tiene asistencia registrada para el día…"**.
- [ ] Escribe `QR-BIENV-ANA` → también lo rechaza (ya entró hoy).
- [ ] Escribe `QR-ROBOT-JORGE` (es del otro evento de hoy) → **"…es del evento 'Taller de Robótica', no de este"**.
- [ ] Escribe `QR-CONF-ANA` → también lo rechaza (es de la Conferencia).
- [ ] Escribe `QR-NO-EXISTE` → **"El código QR no existe o no es válido."**
- [ ] `QR-BIENV-RICARDO` → registra al **invitado** igual que a un alumno.
- [ ] Botón **Presente** de Fernanda → queda registrada como MANUAL.
- [ ] Ve a **Taller de Robótica** → María ya presente; registra `QR-ROBOT-PATRICIA` (docente) y `QR-ROBOT-JORGE`.
- [ ] El historial de cada evento filtra por día con los botones de fecha.
- [ ] Como organizador **no** aparecen los botones ✏️/🗑 (solo el admin corrige).
- [ ] Después de las **20:00** la sesión aparece **CERRADA** y ya no deja registrar (la asistencia se cierra al terminar el evento).

### 3.5 Clima (Escenarios 3 y 4)
- [ ] Clima → deben aparecer **todos** los eventos vigentes, con etiqueta **Al aire libre** o **Techado**.
- [ ] **Consultar** "Semana de Ingeniería" (techada) → muestra pronóstico real (informativo, no la pone en riesgo).
- [ ] **Consultar** "Torneo de Básquetbol" (al aire libre) → si el pronóstico es favorable: **"Pronóstico favorable…"**; si hay lluvia ≥ 60 % o viento ≥ 40 km/h: **"Evento en riesgo…"** y aparecen los botones Mantener / Cambiar ubicación / Reprogramar / Cancelar.
- [ ] Si quedó en riesgo y eliges **Cancelar** → el evento pasa a CANCELADO, su agenda se cancela y los inscritos reciben notificación. **Nunca** se cancela solo.
- [ ] Un evento a más de 15 días → debe avisar que el pronóstico aún no está disponible.

### 3.6 Constancias
- [ ] Constancias → elige **Conferencia de Tecnología** → Generar → **3 emitidas** (Ana, Patricia, Ricardo: 1 de 1 día).
- [ ] Generar otra vez → **"0 emitida(s), 3 ya existían"** (no duplica).
- [ ] Elige **Taller de Programación** → Generar → se emite a quien tenga **al menos un día** de asistencia (Ana y María; Luis también si no lo cancelaste en 3.3). Si cancelaste a Luis, Jorge subió de la lista de espera y el mensaje dice **1 sin asistencia registrada**.
- [ ] En el formulario de Eventos ya **no** existe el campo "Asistencia mínima para constancia".
- [ ] Botón **PDF** → abre la constancia con los **logos del TecNM y del ITCH**, nombre, evento, fecha y folio.
- [ ] Intenta generar constancias de "Semana de Ingeniería" (no ha terminado) → no aparece en la lista de eventos terminados.

- [ ] **Cancha de futbol** (eventos ya realizados): "Torneo Relámpago de Fútbol" → **5 emitidas y 1 sin asistencia** (María no fue);
      "Rally de Activación Física" → **3 emitidas y 1 sin asistencia** (Fernanda no fue).

### 3.7 Reportes
- [ ] **Ocupación por espacio** → aparece la **Cancha de futbol** con 2 eventos (torneo 2 días + rally 1 día).
- [ ] En **Clima → detalle** del Rally se ve la consulta anterior **en riesgo** (lluvia 65 %) que el organizador decidió mantener.
- [ ] Genera **Resumen general** sin fechas → tabla + **gráfica de barras** + **vista previa del PDF** abajo.
- [ ] **Asistencia por evento** → tabla con fila **TOTAL** y gráfica Inscritos vs Asistieron.
- [ ] **Asistencia por participante (estudiantes-eventos)** → cada alumno con sus días asistidos y %.
- [ ] Periodo **"Un día específico"** = **09/11/2026** → solo cuenta las asistencias de ese día.
- [ ] Filtro por **Evento** = Taller → solo ese evento.
- [ ] Fechas al revés (desde 30/11, hasta 01/11) → **"La fecha final no puede ser anterior a la inicial."**
- [ ] **Descargar PDF** (con logos) y **Descargar CSV** (se abre en Excel con acentos bien).
- [ ] Elimina un reporte del historial → desaparece.

### 3.8 Notificaciones
- [ ] Notificaciones → deben aparecer las generadas por inscripciones, lista de espera, cancelaciones y clima.
- [ ] Da de baja "Feria de Ciencias" (Eventos → 🗑) → los inscritos reciben **"Evento dado de baja"**.

---

## 4. ESTUDIANTE (`25520201` / `alumno123` — Carlos)

**Menú:** Inicio, Mis eventos y QR, Constancias, Mis solicitudes, **Mi asistencia**, Notificaciones.
- [ ] **Inicio** → las tarjetas de eventos traen su botón **Inscribirme**; donde ya está inscrito dice **"Ya estás inscrito(a)"**.
- [ ] Botón **Inscribirme** en "Semana de Ingeniería" → **"¡Listo! Quedaste inscrito(a)…"** y desaparece el botón.
- [ ] **Mis eventos y QR** → lista sus eventos; **Mi QR** muestra su código.
- [ ] Botón ✖ para **cancelar** su inscripción a Semana → se cancela.
- [ ] **Mi asistencia** → la de hoy (si el organizador la registró en 3.4).
- [ ] **Notificaciones** → las suyas; **Marcar leída** funciona.
- [ ] Escribe `http://localhost:9091/evento/listarevento` → **Acceso denegado**.
- [ ] **Mis solicitudes** → propone "Rally de Matemáticas" (Académico, Sala, cupo 25) → queda **PENDIENTE**. El admin la aprueba y a Carlos le llega la notificación "Solicitud aprobada".
- [ ] El estudiante **no** tiene botón "Solicitar entrar" (él usa **Inscribirme**).

Sal y entra con **Ana** (`22520101` / `alumno123`):
- [ ] **Constancias** → la de la Conferencia (generada en 3.6). **Ver** la abre y **Descargar** la baja.
- [ ] **Mi asistencia** → 09/11 y 10/11 (Taller) y 20/11 (Conferencia).
- [ ] Abre la constancia de otra persona cambiando el folio en la barra (por ejemplo `.../constancia/pdf/ITCH-2026-E002-I00005`) → **Acceso denegado**.

---

## 5. DOCENTE (`MOPP800101AB1` / `docente123`)

**Menú:** Inicio, Mis eventos y QR, Constancias, Mis solicitudes, Notificaciones, **Asistencia de alumnos**.
- [ ] **Inicio** → las tarjetas traen **Solicitar entrar** (no Inscribirme); en "Muestra de Danza" dice **Solicitud pendiente** (viene en el script).
- [ ] **Asistencia de alumnos** → elige Taller → ve todos los registros; busca "Ana" → filtra; filtra por día 09/11.
- [ ] **Mis eventos y QR** → Conferencia (y Danza si lo inscribiste en 3.3).
- [ ] **Constancias** → la de la Conferencia (constancia de **participación**).
- [ ] `http://localhost:9091/mi/asistencia` → **Acceso denegado** (eso es solo del estudiante).

---

## 6. INVITADO (`SAGR750505XY2` / `invitado123`)

**Menú:** Inicio, Mis eventos y QR, Constancias, Mis solicitudes, Notificaciones.
- [ ] **Inicio** → sin botón Inscribirme; en su lugar **Solicitar entrar**. En "Semana de Ingeniería" dice **Solicitud pendiente** (viene en el script).
- [ ] **Solicitar entrar** a "Muestra de Danza" → "Se envió tu solicitud…"; en **Mis solicitudes** aparece PENDIENTE y se puede retirar (✖).
- [ ] **Mis eventos y QR** y **Constancias** → los suyos (Conferencia).
- [ ] **Notificaciones** → ve las suyas (por ejemplo, la respuesta a sus solicitudes).
- [ ] `http://localhost:9091/consulta/asistencia` → **Acceso denegado**.

---

## 7. Revisión final de reglas

| Regla | Dónde se probó |
|---|---|
| Borrado lógico (estatus 0) y reactivación (0 → 1) | 2.1, 2.2 |
| No eventos en sábado/domingo salvo día habilitado | 2.4, 3.2 |
| Evento que cruza fin de semana: no cuenta sábado/domingo | 3.2 |
| Agenda sin fechas/horas pasadas, sin traslapes | 3.2 |
| Espacio del evento se trae solo pero se puede cambiar | 3.2 |
| Asistencia solo del día, 30 min antes y hasta el final | 3.4 |
| El admin corrige asistencia | 2.5 |
| Inscripción sin reescribir datos (usuario registrado) | 3.3 |
| Lista de espera automática | 3.3 |
| Clima para todos; riesgo solo al aire libre; el organizador decide | 3.5 |
| Constancia con al menos un día de asistencia, con logos | 3.6 |
| Entrada con código QR (Escenario 5) | 3.4 |
| Reportes por rango / día / evento, gráfica, PDF y CSV | 3.7 |
| Cada rol ve solo lo suyo | 4, 5, 6 |
