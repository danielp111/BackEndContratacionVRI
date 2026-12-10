# BackEnd Contratación VRI

Backend del sistema de contratación directa de la Vicerrectoría de Investigaciones (VRI) de la Universidad del Cauca. Este archivo describe el negocio para que cualquier cambio en el código respete las reglas del proceso. El frontend vive en el repositorio hermano `FrontEndContratacionVRI`.

## Stack

- **Lenguaje**: Java, JDK 17.
- **Framework**: Spring Boot 3.x (paquetes `jakarta.*`).
- **Build**: Maven (`pom.xml`).
- **Base de datos**: MySQL 8.4, `utf8mb4` con collation **`utf8mb4_0900_ai_ci`** (sin distinguir mayúsculas ni tildes) en el servidor, la base, todas las tablas y la conexión (`connectionCollation` en la URL JDBC). Todas las tablas deben usar la misma: mezclar collations produce "Illegal mix of collations". Ojo: esta collation es NO PAD (`'OPS'` y `'OPS '` son distintos); por eso los textos se recortan antes de guardar.
- **API**: servicios REST con JSON, consumidos por el frontend en Angular.

Comandos habituales:

```
mvn clean install        # compilar y correr pruebas
mvn spring-boot:run      # levantar el servicio
mvn test                 # solo pruebas

docker compose up -d mysql        # solo la base, para correr la app con mvn
docker compose up -d --build      # base + backend (imagen backendcontratacion, contenedor backEndContratacion)
docker compose logs -f backend    # ver logs del backend
```

El `Dockerfile` compila en dos etapas (Maven → JRE 17), no corre las pruebas (`-DskipTests`) y ejecuta la app con un usuario sin privilegios. Dentro de compose el backend se conecta a MySQL por el nombre de servicio `mysql`.

## Qué problema resuelve

Hoy la VRI registra la contratación directa en un libro de Google Sheets (`documentación/VRI_2026_BASE_CONTRATACIÓN_DIRECTA_2026_VRI.xlsx`): cada abogado tiene su propia hoja, una fórmula las une en "NO MODIFICAR" y de ahí salen el consolidado anual, la lista de chequeo SECOP y los reportes SIRECI. `documentación/INFORMACIÓN VRI.xlsx` dice quién llena cada uno de los 78 campos del contrato.

El sistema reemplaza ese libro por una sola base de datos con usuarios, permisos, validaciones y auditoría. Cubre el ciclo completo: asignación del número de contrato, trámite precontractual y contractual, ejecución y pagos, liquidación, publicación en SECOP II y reporte trimestral SIRECI a la Contraloría.

Escala de referencia (vigencia 2026, enero a marzo): 128 números asignados, 84% de prestación de servicios (OPS), unos 900 contratistas y 100 supervisores en los maestros.

## Glosario

- **VRI**: Vicerrectoría de Investigaciones.
- **OPS**: orden o contrato de prestación de servicios, el tipo más común.
- **TRD**: tabla de retención documental. Cada tipo de contrato pertenece a una serie documental de la TRD, y varios tipos pueden compartirla. Según la hoja CONTROL del libro hay **17 tipos y 15 series**: OPS = `6.1-17.13`, Suministro = `6.1-17.15`, Aprendizaje/Pasantía/Judicatura = `6.1-17.3` (comparten serie), Arrendamiento = `6.1-17.4`, Obra = `6.1-17.12`, Mandato = `6.1-17.11`, Consultoría = `6.1-17.9`, Comodato = `6.1-17.6`, Compraventa = `6.1-17.7`, Transporte = `6.1-17.16`, Consignación = `6.1-17.8`, Contrato interadministrativo = `6.1-17.17`, y los convenios interadministrativo, interinstitucional y marco = `6.1-18.1`, `6.1-18.2`, `6.1-18.3`. Solo las series `6.1-18.x` son de convenio.
- **CDP**: certificado de disponibilidad presupuestal. **RP**: registro presupuestal.
- **PAA**: plan anual de adquisiciones.
- **Ordenador del gasto**: quien firma el contrato (casi siempre el Vicerrector de Investigaciones).
- **Supervisor / interventor**: quien hace seguimiento a la ejecución.
- **SECOP II**: plataforma pública donde se publica el expediente del contrato.
- **SIRECI**: sistema de rendición de cuentas de la Contraloría. Se reporta por trimestre. Los catálogos guardan código y texto ("3 CÉDULA DE CIUDADANÍA"); el código numérico es el que pide el SIRECI.
- **UNSPSC**: códigos de clasificación de bienes y servicios.
- **DV**: dígito de verificación del NIT, se calcula con el algoritmo de la DIAN.

## Roles y permisos

Tres roles (enum `Rol`):

| Rol | Qué hace |
|---|---|
| ADMIN | **Administrador financiero.** Administra usuarios, abogados, maestros y catálogos (incluidos los terceros completos, con sus datos de contacto). Ve y edita todos los contratos: datos, detalle, pagos, cierre (acta final y certificación de pago), anulación y observaciones (las agrega y las resuelve); puede reasignar el responsable. **No crea contratos**: el número lo pide el abogado responsable. |
| ABOGADO | Es el único que crea contratos: a su nombre (`responsableId` = su abogado; otro da 403), y obtiene el número y llena los datos precontractuales y contractuales hasta el acta de inicio (y la fecha de terminación). **Solo lista, lee y modifica sus contratos** (`contrato.responsable_id`): uno ajeno da 403 y no aparece en sus listados. Detalle (CDP, RP, UNSPSC, pólizas, seguimiento, modificaciones) de sus contratos. Lee las observaciones de sus contratos, pero no las agrega ni las resuelve. No registra pagos, el cierre ni la anulación. En maestros **solo crea** personas naturales, jurídicas y proyectos (el contratista, la entidad o el proyecto que necesita su contrato); editarlos e inactivarlos es del ADMIN, y no escribe en los demás maestros. De su ficha de abogado solo cambia sus datos de contacto (correo institucional, teléfono y tarjeta profesional) con `PUT /api/abogados/yo`; lo demás es del ADMIN. |
| VICERRECTOR | Vicerrector de Investigaciones. **Por ahora solo lectura** de todo (salvo usuarios); sus permisos están por definir. |

Antes había FINANCIERO y CONSULTA: FINANCIERO se unió a ADMIN y CONSULTA pasó a VICERRECTOR (`db/migracion-manual/2026-11-29-roles.sql`, ya aplicada a la base de desarrollo). Los campos calculados no los edita nadie. La matriz campo por campo está en `INFORMACIÓN VRI.xlsx` y debe aplicarse en el backend, no solo ocultarse en el frontend.

## Autenticación y autorización

- El inicio de sesión es con Google (OAuth2 / OpenID Connect) usando Spring Security OAuth2. **El sistema no guarda contraseñas.**
- Solo se aceptan correos del dominio de la universidad (`@unicauca.edu.co`); se valida el claim `hd` y el correo del token, y cualquier otro dominio se rechaza.
- Google solo confirma la identidad. El sistema busca el `usuario` por `google_id` (o por correo en el primer ingreso, y entonces guarda el `google_id`). Si no existe o está inactivo, se niega el acceso: los usuarios los crea un ADMIN, no se auto-registran.
- El rol del `usuario` decide los permisos, y para ABOGADO el filtro de contratos es `contrato.responsable_id`.
- Las APIs REST son sin estado: el frontend envía el token en `Authorization: Bearer …` y el backend lo valida en cada petición.

Cómo está hecho (paquete `seguridad` y `configuracion/ConfiguracionSeguridad`):
- El frontend inicia sesión con el botón de Google (Google Identity Services) y envía el **token de identidad** (JWT de Google). El backend es servidor de recursos OAuth2 (`spring-boot-starter-oauth2-resource-server`): valida la firma con las claves públicas de Google, la vigencia, el emisor (`accounts.google.com`), la audiencia = ID de cliente (`vri.auth.google.client-id`, variable `GOOGLE_CLIENT_ID`; no es secreto y no se usa el client secret), `email_verified`, `hd` = `vri.auth.dominio` y que el correo termine en ese dominio (`ValidadorTokenUnicauca`).
- `ConvertidorTokenUsuario` → `ServicioAutenticacion.resolver`: en cada petición busca el usuario por `google_id` (el `sub`) o, en el primer ingreso, por correo y guarda el `google_id`. Si el correo ya está vinculado a otra cuenta de Google, no se reemplaza (403). El principal es `UsuarioAutenticado` (id, correo, nombre, rol, abogadoId); `UsuarioActual` lo da a los servicios.
- Errores (`ManejadorErroresSeguridad`, mismo `ErrorRespuesta`): **401** `GC-0011` sin token, vencido o inválido (incluye otro dominio); **403** `GC-0012` usuario no registrado o inactivo, rol sin permiso, o abogado con un contrato ajeno (`AccesoDenegadoException`).
- Permisos por ruta en `ConfiguracionSeguridad`: GET `/api/**` para todos los roles (salvo `/api/usuarios/**`, solo ADMIN); `POST /api/contratos` (crear), solo ABOGADO; `POST /api/contratos/migrados` (contratos migrados del Excel), solo ADMIN; escribir en `/api/contratos/**` ADMIN y ABOGADO, salvo pagos (`/api/contratos/*/pagos/**`), `/cierre`, `/anular`, `POST /{id}/observaciones` y `/observaciones/*/resolver`, solo ADMIN; `POST` en `/api/terceros/naturales`, `/api/terceros/juridicas` y `/api/proyectos`, ADMIN y ABOGADO (solo crear: PUT y PATCH siguen siendo del ADMIN); `PUT /api/abogados/yo` (sus datos de contacto), solo ABOGADO; cualquier otra escritura en `/api/**`, solo ADMIN. El filtro por responsable lo aplica `ControlAccesoContratos` en el dominio de contratos (servicio del contrato, `ContratoDetalleSoporte` y observaciones). Sin usuario autenticado (llamadas internas, pruebas de servicio) no se restringe.
- `GET /api/auth/yo`: el usuario autenticado, su rol y su `abogadoId`, para que el frontend arme los menús.
- **Primer admin** (`AdminInicial`): al arrancar crea el ADMIN de `vri.auth.admin-inicial` (variable `VRI_ADMIN_INICIAL`, por defecto `danielp@unicauca.edu.co`) si ese correo no existe; si existe no lo toca. Un ADMIN no puede quitarse su rol ni inactivarse (400).
- Auditoría: `creado_por`/`actualizado_por` (JPA Auditing), el autor y quien resuelve las observaciones y `pago.registrado_por` se llenan con el usuario autenticado.
- **Tokens locales (solo desarrollo)**: con el perfil `dev` (`application-dev.properties`) y `VRI_CLAVE_TOKENS_LOCALES` en `.env` (no se versiona; ver `.env.ejemplo`), el backend también acepta tokens HS256 con emisor `vri-local` firmados con esa clave, que pasan las mismas reglas de audiencia y dominio y se buscan solo por correo (no tocan el `google_id`). Se generan con `python herramientas/token-local.py <correo>` (`--nueva-clave` crea la clave). Así se prueba con Postman y newman sin Google: las colecciones usan `Authorization: Bearer {{token}}` (variable `token`, en newman `--env-var token=...`). `postman/Autenticacion.postman_collection.json` prueba los roles: firma los tokens de los demás usuarios con la variable `claveTokens` (la del `.env`). docker compose activa el perfil `dev` por defecto: **en producción, otro perfil y sin clave.**
- Pruebas: `PruebaIntegracionBase` crea un ADMIN (`admin.pruebas@unicauca.edu.co`) antes de cada prueba y firma tokens locales con la clave de `src/test/resources/application.properties`; `comoUsuario(u)` cambia de usuario y `anonimo()` quita el token.

## Ciclo de vida del contrato

Estados: `EN_TRAMITE` → `SUSCRITO` → `EN_EJECUCION` → `TERMINADO` → `LIQUIDADO`; `SUSPENDIDO` mientras una suspensión cubre la fecha de hoy (sale de EN_EJECUCION y vuelve a él), y `ANULADO` para un número asignado que no se usó.

- El estado se guarda en `contrato.estado`, pero nadie lo escribe: el sistema lo recalcula al guardar a partir de las fechas (`ContratoEntity.recalcularEstado(hoy)`). Sin suscripción = EN_TRAMITE; con suscripción = SUSCRITO; con inicio = EN_EJECUCION; con terminación = TERMINADO; con acta final = LIQUIDADO.
- **Cada estado empieza el día de su fecha**: una fecha registrada a futuro (p. ej. la terminación que pacta el acta de inicio) se acepta, pero solo cuenta desde ese día; hasta entonces el contrato sigue en el estado anterior (EN_EJECUCION con una terminación futura). La tarea diaria `TareaEstadosContrato` (dominio `contrato`, 00:05 hora de Colombia y al arrancar) pasa al estado que corresponde a los contratos cuya fecha llegó (`IContratoServicio.actualizarEstadosPorFecha(hoy)`), después de sincronizar las suspensiones. También revisa los que tienen alguna fecha futura: así devuelve a su estado a los guardados antes de esta regla (p. ej. TERMINADO con la terminación por llegar). "Hoy" sale del bean `Clock` de `configuracion/ConfiguracionReloj` (zona `America/Bogota`); las pruebas lo fijan al 31 de diciembre del año en curso (`RelojPruebas`).
- ANULADO es la única acción explícita (`PATCH /api/contratos/{id}/anular` con motivo, solo ADMIN): solo desde EN_TRAMITE, irreversible, el contrato queda de solo lectura (no admite cambios ni observaciones nuevas) y su número no se reutiliza.
- **SUSPENDIDO** (dominio `suspension`, tabla `suspension_contrato`): cuando la fecha de hoy entra en el periodo de una suspensión, el contrato pasa a SUSPENDIDO y la suspensión guarda su `estado_anterior`; al terminar el periodo vuelve a ese estado. Lo hacen la tarea diaria `TareaEstadosContrato` y cada cambio de una suspensión. `recalcularEstado()` no toca un contrato suspendido. Mientras dura, el contrato no admite cambios (ver "Suspensiones" en las reglas).
- Mientras está EN_TRAMITE el contrato se guarda incompleto. Registrar la fecha de suscripción exige: clase, contratista, ordenador, tipo de seguimiento, valor sin IVA, IVA, plazo, rubro, fuente de financiación, tipo de anticipo, dependencia solicitante, al menos un CDP y al menos un código UNSPSC (el 400 dice cuáles faltan). Registrar la fecha de inicio exige al menos un RP. No se borra el único CDP ni el único código UNSPSC de un contrato suscrito, ni el único RP de uno con fecha de inicio.
- El abogado lo lleva desde el número hasta el acta de inicio (`PUT /api/contratos/{id}`); el administrador financiero (ADMIN) registra el cierre (`PATCH /{id}/cierre`: terminación, acta final y certificación de pago). La fecha de terminación y la terminación pactada solo las registra el ADMIN (con el `PUT` o el cierre): si un abogado las cambia o las quita en el `PUT`, 403 (`ControlAccesoContratos.verificarFechasDeTerminacion`); reenviarlas sin cambios sí se permite.
- Desde la suscripción, el contrato entra al reporte SIRECI y se reporta cada periodo mientras esté vivo, incluso en años siguientes. El reporte F5.2 se genera por mes (ver `reporte_sireci_contrato`).

## Reglas de negocio

### Numeración
- Formato `serie/NNN`, por ejemplo `6.1-17.13/023`. Consecutivo de 3 dígitos con ceros a la izquierda (desde 1000 crece a 4 dígitos en lugar de fallar).
- Un consecutivo por **serie documental** y por año, no por tipo: los tipos que comparten serie (Aprendizaje, Pasantía y Judicatura) no repiten números entre sí.
- El número lo asigna `INumeracionServicio.generarNumero(tipoContratoId, anio)` en la misma transacción que crea el contrato: asegura la fila (serie, año) con `INSERT … ON DUPLICATE KEY UPDATE`, la bloquea con `SELECT … FOR UPDATE`, incrementa `ultimo_numero` y devuelve `serie/NNN`. Si la transacción del contrato falla, el número no se consume. El tipo y su serie deben estar activos. Probado con llamadas concurrentes en H2 y en MySQL.
- No usar una transacción aparte (`REQUIRES_NEW`) para crear la fila (cada petición necesitaría dos conexiones y el pool se agota con muchas peticiones simultáneas), ni `INSERT IGNORE` (toma un bloqueo compartido y produce deadlocks al pasar a `FOR UPDATE`), ni un `FOR UPDATE` sobre una fila que aún no existe (bloquea el hueco del índice en InnoDB).
- El número es único. Un número asignado y no usado queda en estado `ANULADO`: nunca se borra ni se reutiliza.
- Un contrato de un año anterior que sigue vivo se reporta en SIRECI con prefijo `AN25-`, `AN24-`… delante del número.
- **Contratos migrados** (`POST /api/contratos/migrados`, solo ADMIN): contratos que ya existían antes del sistema. Llevan **uno de los dos** (400 si vienen ambos o ninguno, con el error en `numeroHeredado`):
  - `consecutivo`: el número original con el formato del sistema (`serie/NNN`). `INumeracionServicio.registrarNumeroExistente(tipoContratoId, anio, consecutivo)` asegura y bloquea la fila del consecutivo (igual que `generarNumero`) y la sube hasta ese número si es mayor (`ConsecutivoEntity.alcanzar`): los contratos nuevos siguen después del mayor registrado y un número menor no la baja. Un número ya usado en la serie y el año da 409 ("Ya existe el contrato … de …"); los tipos que comparten serie tampoco lo repiten.
  - `numeroHeredado`: un número con otro formato ("CONV-07 de 2015"), hasta 60 caracteres, único (409 si se repite). **No consume consecutivo**: el contrato queda con `consecutivo` nulo. Un número con el formato del sistema (`INumeracionServicio.tieneFormatoDelSistema`: el código de una serie existente, `/` y al menos 3 dígitos) no es heredado: 400, se registra con su consecutivo.
  - El año va de 2000 al año actual (no aplica `anios-atras`) y se admiten tipos y series **inactivos** (son contratos históricos). El resto del cuerpo es el del `PUT`. El número heredado no se cambia después de crear. La creación normal (`POST /api/contratos`) no recibe `numeroHeredado` ni `consecutivo` (400).

### Campos calculados (no se guardan, se calculan en vistas o en el dominio)

Se calculan en el código (`CalculadoraResumen`, sin base de datos, probada con fechas fijas) a partir de los totales de modificaciones y pagos. La vista SQL `v_contrato_resumen` para los reportes se creará en la fase 4 con las mismas fórmulas. Porcentajes, valor diario y días ejecutados con 2 decimales.

- Valor inicial = valor sin IVA + IVA.
- Valor final = valor inicial + adiciones en valor. Plazo total = plazo + días de adición.
- Pagos acumulados = suma de los pagos.
- Saldo = valor inicial + adiciones − pagos acumulados − anticipo (= valor final − pagos − anticipo). Nunca negativo: un pago, una adición reducida o borrada o un valor del contrato más bajo que lo dejen negativo dan 400.
- Valor diario = valor final ÷ plazo total. Días ejecutados = pagos acumulados ÷ valor diario.
- Avance físico real = días ejecutados × 100 ÷ plazo total.
- Avance presupuestal real = (pagos acumulados + anticipo) × 100 ÷ valor final.
- Avance físico programado = días transcurridos desde el inicio, contando el de inicio y hasta hoy, × 100 ÷ plazo total, con tope de 100; 0 sin fecha de inicio y 100 desde la fecha de terminación (una terminación futura todavía no cuenta). El avance presupuestal programado es el mismo porcentaje (el Excel usaba la fórmula del real para los dos).
- Tipo de adición (VALOR, TIEMPO, VALOR_TIEMPO o SIN_ADICION) = según las sumas de las modificaciones; "no se ha adicionado" no se registra como fila.
- Fecha de terminación estimada = inicio + plazo total − 1, mientras no haya fecha de terminación. Semestre en que finaliza ("2026-2") = de la fecha de terminación o, si no hay, de la estimada.
- Dependencia de afectación: es el nombre del rubro presupuestal (`rubro_presupuestal.nombre`), no una dependencia del catálogo. Nombre, cédula y cargo del ordenador: del periodo de ordenador del gasto (`ordenador_gasto` y su tercero). Datos del contratista y supervisor: del maestro de terceros. DV: algoritmo DIAN. Edad: desde la fecha de nacimiento.

### Obligatoriedad condicional (bloquean el guardado)
- Recursos de contrato o convenio interadministrativo = SI exige NIT y DV de la entidad; NO los deja vacíos.
- Persona natural no puede tener tipo de documento NIT. NIT exige número y DV; cédula o RUT exige número de cédula; cédula de extranjería exige su número. Igual para supervisor e interventor.
- Tipo de seguimiento "Supervisor" exige supervisor; "Interventor" exige interventor; "Interventor y Supervisor" exige ambos. Se aplica al suscribir (la lista de "faltan" incluye "supervisor" o "interventor"), al agregar un periodo (un rol que el tipo no admite da 400) y al cambiar el tipo del contrato (no puede dejar periodos que no cuadren).
- Clase "30 OTROS" exige describir la otra clase; cualquier otra clase la deja vacía. Se decide con `ClaseContratoEntity.esOtros()` (código 30 en el ámbito CONTRATO), no comparando textos.
- Anticipo "No pactados" exige valor 0; "Anticipo" o "Pago anticipado" exige valor.
- Adición en valor exige valor; en tiempo exige días; en valor y tiempo exige ambos.
- Fecha de terminación exige fecha de inicio; inicio exige suscripción y al menos un RP; acta final exige terminación. La suscripción exige al menos un CDP y un código UNSPSC.
- Si el número de pagos es N, los pagos 1 a N son obligatorios: el acta final (liquidación) exige al menos N pagos registrados. **No se registran más de N** (400: "El contrato … pactó N pagos y ya los tiene registrados: no admite el pago N+1"), y sin número de pagos pactados (nulo o 0) no se registra ninguno. Así, un contrato liquidado tiene exactamente N pagos. En el `PUT` del contrato, `numero_pagos` no puede quedar por debajo de los pagos ya registrados (400 con el error también en `errores.numeroPagos`; `ReglaNegocioException` admite el campo).
- Un contrato **LIQUIDADO** a la fecha de hoy (el acta final ya llegó; se usa `estadoSegunFechas` con el `Clock`) no admite crear, corregir ni borrar pagos (400: "El contrato … está liquidado: no admite cambios en sus pagos"). Con el acta final registrada pero aún por llegar, el último pago se puede corregir pero no borrar (el acta exige los N pagos).

### Avisos (no bloquean; van en `advertencias`)
- El contratista tiene otro contrato no anulado en el año: posible fraccionamiento.
- La suma de los CDP con valor es menor que el valor final.
- La suma de los RP con valor es distinta del valor final (valor inicial + adiciones en valor): "es menor que" o "supera" el valor final del contrato. Sale al guardar un RP, al registrar o editar una adición y en `GET /api/contratos/{id}`; solo si hay algún RP con valor y el contrato tiene valor final.
- La suma de los RP con valor supera la suma de los CDP con valor. Sale al guardar un RP o un CDP (uno editado puede quedar por debajo) y en `GET /api/contratos/{id}`; solo si hay RP y CDP con valor.
- Solo cuentan los CDP y RP con valor (los migrados del Excel solo traen el número). Los avisos de RP están en `ContratoDetalleSoporte` (`advertenciaRp`, `advertenciaRpValorFinal` y `advertenciaRpSuperaCdp`), junto a `advertenciaCdp`.
- Las adiciones en valor superan el 50 % del valor inicial (límite de la Ley 80). Ya no se pueden registrar así (ver "Límites"); el aviso queda para los contratos guardados antes de esa regla.

### Límites
- Objeto y observaciones: máximo 390 caracteres.
- Saldo y valor inicial no negativos. Porcentajes entre 0 y 100.
- **Tope del 50 % del valor inicial** (valor sin IVA + IVA), que bloquea (400): el valor del anticipo ("Anticipo" o "Pago anticipado") y la **suma** de las adiciones en valor (VALOR y VALOR_TIEMPO; las de solo tiempo no cuentan) no pueden superarlo; el 50 % exacto se permite. Se valida al registrar o editar el anticipo (en el contrato) o una adición (cuenta el valor nuevo de la que se edita), y al cambiar el valor sin IVA o el IVA (el valor inicial no puede bajar del doble del anticipo ni de la suma de las adiciones en valor). La regla común es `ContratoDetalleSoporte.noSuperaLaMitad`; la de las adiciones, `validarSumaAdiciones`.
- Valores en pesos **enteros, sin centavos**: valor sin IVA, IVA, valor del anticipo, valor del CDP y del RP, valor de la adición y valor del pago (`@Digits(integer = 16, fraction = 0)`; con centavos, 400 con el error en el campo). `1500000.00` se acepta porque Jackson quita los ceros decimales. Las columnas siguen en `DECIMAL(18,2)`; los calculados que salen de divisiones (valor diario, días ejecutados, avances) conservan 2 decimales.
- Fecha de suscripción dentro del año de la vigencia.
- Los campos de lista solo aceptan valores activos del catálogo.
- Avisar (sin bloquear) si un contratista tiene más de un contrato en el año: posible fraccionamiento.

### Suspensiones
- Solo se suspende un contrato en ejecución a la fecha de hoy (inicio ya llegado, sin terminación ni acta final llegadas); crear, editar o borrar una suspensión exige lo mismo (un contrato ya suspendido lo cumple).
- Con una terminación futura registrada, la suspensión debe terminar antes de ella (400).
- Fin ≥ inicio; el inicio no es anterior al del contrato; las suspensiones de un contrato no se cruzan (409). Se pueden registrar con fecha pasada, pero no sobre pagos ya registrados (400): en la suspensión la ejecución está detenida. Por lo mismo, un pago no puede tener fecha dentro de una suspensión, aunque ya haya terminado.
- La fecha de terminación (en el `PUT` o en el cierre) no puede caer dentro de una suspensión ni antes de que termine una (400): primero se acorta o se borra la suspensión.
- **Bloqueo**: con el contrato SUSPENDIDO, el servicio rechaza con **409 `GC-0013`** (`ContratoSuspendidoException`) el `PUT` del contrato (incluye el presupuesto), el cierre, `contrato_sireci` y crear, editar o borrar CDP, RP, UNSPSC, pólizas, seguimiento y pagos. Se permiten el **otrosí** (modificaciones: formaliza los ajustes de la suspensión, como ampliar el plazo), las propias suspensiones (para corregirlas o terminarlas antes), las observaciones del ADMIN y toda lectura.
- La verificación la da `IVerificadorSuspension` (dominio `suspension`), que usan `ContratoDetalleSoporte` (`contratoEditable` y `contratoBloqueado` la aplican; `contratoBloqueadoAunSuspendido` no, para el otrosí y las suspensiones), `ContratoServicioImpl`, `PagoServicio` y `ContratoSireciServicioImpl`. Mira las fechas de las suspensiones, no solo el estado guardado: el bloqueo empieza y termina el día exacto aunque la tarea diaria no haya corrido, y de paso pone el estado al día.

## Entidades que gestiona el sistema (30 tablas, en MySQL)

Convenciones del modelo:
- Llaves primarias `id BIGINT AUTO_INCREMENT`, salvo donde se indica otra.
- Dinero en `DECIMAL(18,2)` (pesos colombianos; la API solo recibe pesos enteros, ver "Límites"), porcentajes en `DECIMAL(5,2)`, fechas en `DATE`, marcas de tiempo en `DATETIME`.
- Los enumerados se guardan como `VARCHAR` con los valores indicados (en JPA, `@Enumerated(EnumType.STRING)`).
- Los campos que apuntan a `catalogo_item` deben pertenecer al catálogo indicado entre paréntesis.
- Todas las tablas de negocio llevan además `creado_en`, `creado_por`, `actualizado_en` y `actualizado_por` (no se repiten abajo).
- Nada calculado se guarda: valor inicial, valor final, plazo total, pagos acumulados, saldo, días ejecutados y avances salen de la vista `v_contrato_resumen` (fórmulas en "Campos calculados").

### 1. Maestros y catálogos

**Vigencia**: no es una tabla. Es el año del contrato, guardado como número (`contrato.anio`, `consecutivo.anio`) y validado entre 2000 y 2100. Un contrato nuevo solo se crea en el año actual o en los `vri.contrato.anios-atras` anteriores (por defecto 1: en enero aún se puede numerar un trámite del año que terminó). Los contratos existentes de años anteriores se siguen editando y reportando.

**`serie_documental`**: serie de la TRD; es el prefijo del número del contrato y la unidad del consecutivo.

| Campo | Tipo | Llave / regla |
|---|---|---|
| id | BIGINT | PK |
| codigo | VARCHAR(20) | Único, formato TRD, ej. `6.1-17.13`. No se puede cambiar si ya hay contratos con la serie |
| es_convenio | BOOLEAN | Lo calcula el sistema: verdadero si el código empieza por `6.1-18.`. No se recibe ni se edita |
| activo | BOOLEAN | Inactiva: sus tipos no se ofrecen ni generan números |

**`tipo_contrato`**: tipo de contrato (OPS, Suministro, Pasantía…).

| Campo | Tipo | Llave / regla |
|---|---|---|
| id | BIGINT | PK |
| nombre | VARCHAR(80) | Único (sin distinguir mayúsculas). Con tildes y bien escrito, se muestra al usuario y en reportes. No se puede cambiar si ya hay contratos del tipo |
| serie_id | BIGINT | FK `serie_documental`. Varios tipos pueden compartir serie. No se puede cambiar si ya hay contratos del tipo; al asignarla o cambiarla debe estar activa |
| activo | BOOLEAN | Inactivo: no se ofrece para contratos nuevos ni genera números |

**`consecutivo`**: último número emitido por serie y año.

| Campo | Tipo | Llave / regla |
|---|---|---|
| serie_id | BIGINT | PK compuesta, FK `serie_documental` |
| anio | SMALLINT | PK compuesta. Número entre 2000 y 2100 (no hay tabla de vigencias) |
| ultimo_numero | INT | Se incrementa con bloqueo de fila (`SELECT … FOR UPDATE`); ver "Numeración" |

**Uso por contratos.** "Ya hay contratos que usan la serie o el tipo" lo responde la interfaz `UsoTipoContratoChecker`, implementada en el dominio de contratos (`UsoTipoContratoCheckerContratos`): un tipo está usado si tiene contratos; una serie, si tiene contratos o si ya emitió algún número en cualquier año (consecutivo > 0), lo que cubre los números de la carga inicial, emitidos antes de que existiera la tabla `contrato`.

**Carga inicial.** `src/main/resources/data.sql` carga las 15 series, los 17 tipos y el consecutivo 2026 de cada serie con el último número usado según la hoja CONTROL (fila 3, CANTIDAD): OPS 108, Suministro 15, `6.1-17.3` 1, Consultoría 1, Compraventa 3 y el resto 0. Corre en cada arranque (`spring.sql.init.mode=always`, `spring.jpa.defer-datasource-initialization=true`) y es idempotente: `INSERT IGNORE` con ids fijos, así nunca sobrescribe un consecutivo que avanzó ni recrea un tipo renombrado o reactiva uno inactivado. **Antes de producción** pasar a Flyway y dejar `ddl-auto=validate`.

**`clase_contrato`**: clases oficiales SIRECI de contratos y de convenios (dominio `clasecontrato`).

| Campo | Tipo | Llave / regla |
|---|---|---|
| id | BIGINT | PK |
| codigo_sireci | INT | Código oficial de la Contraloría, positivo. No se puede cambiar después de crear |
| nombre | VARCHAR(120) | Texto oficial con tildes (mayúsculas como en el SIRECI), tal como se escribe |
| ambito | VARCHAR(10) | CONTRATO o CONVENIO. No se puede cambiar después de crear |
| activo | BOOLEAN | Inactiva: no se ofrece para contratos nuevos; los que ya la tienen la conservan |

- Único por (ambito, codigo_sireci) (`uk_clase_contrato_ambito_codigo`): las clases de convenio reinician su numeración en 1.
- `ClaseContratoEntity.esOtros()`: verdadero solo para el código 30 en el ámbito CONTRATO ("30 OTROS"). La API lo devuelve como `esOtros`, junto con `codigoSireci`, `nombre` y `etiqueta` ("23 PRESTACIÓN DE SERVICIOS").
- El código **99999998** ("no se diligencia información para este formulario en este período") **no es una clase**: pertenece al reporte SIRECI. Crearlo responde 400 y no está en la carga inicial.
- Carga inicial (`data.sql`, ids 1 a 32): las 30 clases de contrato de la hoja CONTROL (columna A, filas 290 a 319) y las 2 de convenio (filas 322 y 323: "1 CONTRATO / CONVENIO INTERADMINISTRATIVO" y "2 CONVENIO DE COOPERACIÓN (NACIONAL / INTERNACIONAL)"), con número y texto separados. Única corrección al texto del Excel: "COMISION" → "COMISIÓN".
- El dominio de contratos valida la clase con `IClaseContratoServicio.obtenerClaseValida(id, actual)` (debe estar activa si cambia).

**`tipo_garantia`** y **`riesgo_asegurado`**: listas oficiales del SIRECI para las pólizas (formulario F5.4, columnas N y O; el F5.2 también podrá usarlas). Dominio `garantia`.

| Campo | Tipo | Llave / regla |
|---|---|---|
| id | BIGINT | PK |
| codigo | INT | Código del SIRECI. Único (`uk_tipo_garantia_codigo`, `uk_riesgo_asegurado_codigo`). No son consecutivos (riesgos: 1 a 26, 30, 40 a 51, 61 a 66, 70, 76 a 79, 85 a 87, 91 y 99999998) y no se renumeran |
| nombre | VARCHAR(150) | Texto exacto de la lista del SIRECI. **No es único** en `riesgo_asegurado` |

- **Solo lectura**: se cargan en `data.sql` (`INSERT IGNORE` con la llave natural `codigo`) y no hay endpoints para crear ni editar, ni columna `activo`. El aplicativo de la Contraloría compara el texto completo: se conservan las abreviaturas, los errores de ortografía ("SUMISTRADOS", "DOFERTA") y los **dobles espacios** ("INVER␣␣DL", "SUMIN␣␣+"). Editar por la API los dañaría (Jackson colapsa los espacios repetidos). Si la Contraloría cambia la lista, se cambia `data.sql`.
- No se usó el catálogo genérico (`catalogo_item`) porque su nombre es único por catálogo y la lista oficial repite textos: los riesgos 49 y 50, y 64 y 65, tienen el mismo texto con códigos distintos.
- Tipos de garantía: 6 (1 PÓLIZA … 6 NO CONSTITUYÓ GARANTÍAS). Riesgos asegurados: 55 filas; cada combinación de riesgos es **un solo valor** y no se separa en riesgos individuales.
- **99999998** ("NO SE DILIGENCIA INFORMACIÓN PARA ESTE FORMULARIO EN ESTE PERÍODO DE REPORTE", `RiesgoAseguradoEntity.CODIGO_SIN_INFORMACION`, `esSinInformacion()`) se carga para el reporte, pero no es un riesgo: no sale en la lista para escoger (quedan 54) y una póliza no lo acepta (400).
- La etiqueta es "código + nombre" ("1 PÓLIZA", "12 SERIEDAD D LA OFERTA + CUMPLIMIENTO"), el formato del SIRECI.
- La fuente es la lista entregada por la VRI (el libro `formulario 2.xlsx` del F5.4 no está en `documentación/`).

**`catalogo`** y **`catalogo_item`**: listas cortas (dominio `catalogo`).

| `catalogo` | Tipo | Llave / regla |
|---|---|---|
| id | BIGINT | PK |
| codigo | VARCHAR(40) | Único, en mayúsculas (TIPO_IDENTIFICACION, ASEGURADORA). No cambia después de crear: el programa lo usa (`CodigoCatalogo`) |
| nombre | VARCHAR(120) | Obligatorio |
| descripcion | VARCHAR(300) | Opcional |
| activo | BOOLEAN | Inactivo: sus ítems no se ofrecen (el selector queda vacío) ni se aceptan en registros nuevos |

| `catalogo_item` | Tipo | Llave / regla |
|---|---|---|
| id | BIGINT | PK |
| catalogo_id | BIGINT | FK `catalogo`. No cambia: un ítem no se mueve de catálogo (el catálogo va en la URL) |
| codigo | VARCHAR(40) | Mnemónico que usa el programa (CC, NIT, SUPERVISOR), en mayúsculas. No cambia después de crear. Único por catálogo |
| codigo_sireci | VARCHAR(10) | Opcional: el número que pide el SIRECI ("3" de "3 CÉDULA DE CIUDADANÍA"). Fuente de financiación y aseguradora no lo tienen |
| nombre | VARCHAR(150) | Tal como se escribe (textos oficiales del SIRECI en mayúsculas, con tildes). Único por catálogo (sin mayúsculas ni tildes) |
| orden | INT | Posición en los selectores, que se ordenan por orden y luego por nombre |
| activo | BOOLEAN | Inactivo: no se ofrece en formularios nuevos; los registros existentes lo conservan |

- La etiqueta es "código SIRECI + nombre" ("3 CÉDULA DE CIUDADANÍA") o solo el nombre si no hay código SIRECI.
- **Validador reutilizable** `ICatalogoItemServicio.validarItem(itemId, codigoCatalogo)`: el ítem debe existir, pertenecer a ese catálogo, estar activo y su catálogo también; si no, 400. Las entidades que referencian ítems lo llaman **solo cuando el ítem se asigna o cambia** (tercero y abogado para `tipo_identificacion_id`; luego el contrato para seguimiento, anticipo, adición, fuente y aseguradora).
- Carga inicial (`data.sql`, sin ids fijos: clave natural catálogo + código): desde la hoja CONTROL, TIPO_IDENTIFICACION (A348:A351: NIT, RUT, CC, CE), NATURALEZA (A341:A343: NATURAL, JURIDICA, CONSORCIO_UT), TIPO_SEGUIMIENTO (A356:A358: INTERVENTOR, SUPERVISOR, INTERVENTOR_SUPERVISOR), TIPO_ANTICIPO (A363:A365: ANTICIPO, PAGO_ANTICIPADO, NO_PACTADO), TIPO_ADICION (A369:A372: VALOR, TIEMPO, VALOR_TIEMPO, SIN_ADICION) y FUENTE_FINANCIACION (A455:A459: Funcionamiento, Inversión, SGR, Externos, Otro; sin código SIRECI). Se excluyen las opciones "no se diligencia información para este formulario en este período de reporte" (pertenecen al reporte SIRECI); "4 NO SE HA ADICIONADO..." sí es un valor real. ASEGURADORA no está en CONTROL: sale de la columna COMPAÑIA ASEGURADORA de los contratos, unificada en 4 (SEGUROS MUNDIAL, SEGUROS DEL ESTADO, SURA, ASEGURADORA SOLIDARIA DE COLOMBIA; las variantes "S.A", "SA" y sin "DE COLOMBIA" eran la misma); "N/A" (105 contratos) significa sin póliza y no se carga.
- **Migración manual** `db/migracion-manual/2026-11-27-catalogo.sql`: pasa una base existente del modelo anterior (catálogo como texto en `catalogo_item.catalogo`) a este, conservando los ids. Una base nueva no la necesita. Ya se aplicó a la base de desarrollo.

**`tercero`**: contratistas, supervisores, interventores, ordenadores, directores de proyecto y entidades financiadoras. Herencia JPA `JOINED`: los datos comunes en `tercero` y los propios en `persona_natural` o `persona_juridica` (PK = FK `tercero_id`).

| Campo | Tipo | Llave / regla |
|---|---|---|
| id | BIGINT | PK |
| naturaleza | VARCHAR(10) | NATURAL o JURIDICA. Columna discriminadora: no cambia después de crear el tercero |
| tipo_identificacion_id | BIGINT | FK `catalogo_item` (TIPO_IDENTIFICACION) |
| numero_documento | VARCHAR(20) | Único junto con el tipo (`uk_tercero_documento`). Si es NIT: solo dígitos, sin DV |
| dv | CHAR(1) | Calculado con el algoritmo DIAN al guardar, solo para NIT; la API no lo recibe |
| nombre_completo | VARCHAR(200) | Lo arma el sistema: nombres + apellidos o razón social. Para buscar y mostrar |
| correo | VARCHAR(120) | |
| direccion | VARCHAR(200) | |
| telefono | VARCHAR(20) | |
| celular | VARCHAR(20) | |
| activo | BOOLEAN | |

El NIT se reconoce por el **código mnemónico** del tipo de identificación, configurado en `vri.tipo-identificacion.codigo-nit` (`NIT`; su código SIRECI es 1, según la lista "TIPO DE DOCUMENTO" de la hoja CONTROL). Persona natural no admite NIT.

**`persona_natural`**: nombres VARCHAR(100) y apellidos VARCHAR(100) obligatorios; fecha_nacimiento DATE (pasada; la edad se calcula), ciudad_nacimiento VARCHAR(80), fecha_expedicion DATE (no anterior al nacimiento), lugar_expedicion VARCHAR(80), profesion VARCHAR(120), tarjeta_profesional VARCHAR(40), entidad_tarjeta VARCHAR(120), correo_institucional VARCHAR(120).

**`persona_juridica`**: razon_social VARCHAR(200) obligatoria; representante_legal_id BIGINT opcional, FK a `persona_natural` (la base impide que sea jurídica). Al asignarlo o cambiarlo debe existir y estar activo. es_consorcio_union_temporal BOOLEAN (falso por defecto).

Naturaleza para el SIRECI (catálogo `NATURALEZA`): sale del tercero, sin guardarla aparte. Persona natural → 1 PERSONA NATURAL; persona jurídica → 2 PERSONA JURÍDICA, o 3 P JURÍDICA - UNIÓN TEMPORAL o CONSORCIO si `es_consorcio_union_temporal`. La columna discriminadora `naturaleza` (NATURAL/JURIDICA) no cambia.

**`ordenador_gasto`**: periodo en que una persona natural firma contratos como ordenador del gasto (o su delegado) con un cargo (dominio `ordenador`). No repite datos personales: nombre y cédula vienen del tercero.

| Campo | Tipo | Llave / regla |
|---|---|---|
| id | BIGINT | PK |
| tercero_id | BIGINT | FK a `persona_natural` (la base impide que sea jurídica). Debe existir y estar activo al asignarlo o cambiarlo |
| cargo | VARCHAR(120) | Obligatorio, tal como se escribe (ej. "Vicerrector de Investigaciones", "Rector") |
| es_delegado | BOOLEAN | Verdadero si firma por delegación |
| acto_delegacion | VARCHAR(200) | Número y fecha de la resolución. Obligatorio si es_delegado; vacío si no |
| fecha_desde | DATE | Obligatoria |
| fecha_hasta | DATE | Obligatoria al crear y al actualizar (400 si falta), ≥ fecha_desde. La columna admite nulo solo por los periodos abiertos de la carga inicial: se leen como abiertos y al editarlos hay que ponerle fecha |
| activo | BOOLEAN | |

- Único por (tercero_id, cargo, fecha_desde) (`uk_ordenador_gasto_periodo`), que además hace idempotente la carga inicial.
- Un mismo tercero no puede tener dos periodos **activos** con el mismo cargo que se crucen (409); el cargo se compara sin mayúsculas ni tildes. Un periodo inactivo no bloquea, y reactivarlo vuelve a validar el cruce.
- No hay borrado: se inactiva o se cierra el periodo (`PATCH /{id}/cerrar`). Si ya hay contratos (`UsoOrdenadorChecker`, que consulta `contrato.ordenador_gasto_id`), el tercero, el cargo y la fecha desde no se pueden cambiar; cerrar sí.
- El contrato guardará `ordenador_gasto_id` (el periodo, no la persona) y lo validará con `IOrdenadorGastoServicio.obtenerOrdenadorValido(id, actual, fechaSuscripcion)`: activo si cambia, y la fecha de suscripción siempre dentro del periodo. Así se corrige un error del Excel: allí el cargo se busca con `BUSCARV` por el nombre y, si una persona tiene dos cargos, devuelve siempre el primero.
- La API devuelve `nombre`, `cedula` y `tipoIdentificacion` del tercero junto con el `cargo`, listos para el SIRECI ("nombre, cédula y cargo del ordenador del gasto o su delegado").
- Carga inicial (`data.sql`): valores distintos de la hoja CONSOLIDADO ANUAL (columnas N, O y P; 127 contratos, 2 combinaciones) y de la lista ORDENADOR DEL GASTO de CONTROL (A428:C436): 8 personas y 9 combinaciones de nombre, cédula y cargo. Las 8 personas se crean como persona natural con cédula si no existe ya un tercero con esa cédula (clave natural, sin ids fijos); nombres tal como vienen (mayúsculas, sin tildes), separados tomando las dos últimas palabras como apellidos. Solo las 2 combinaciones con contratos en 2026 tienen periodo: Francisco José Pino Correa, Vicerrector de Investigaciones, y Deibar René Hurtado Herrera, Rector, desde 2026-01-01, abiertos, no delegados, **por confirmar**. Las otras 7 combinaciones quedan sin periodo hasta que la VRI entregue sus fechas. Cargo corregido: "VICERECTOR" (sic) → "Vicerrector".

**`proyecto`**

| Campo | Tipo | Llave / regla |
|---|---|---|
| id_proyecto | INT | PK (código institucional que digita el usuario, ej. 5019). No autoincremental, positivo, no cambia después de crear |
| nombre | VARCHAR(400) | Obligatorio |
| director_tercero_id | BIGINT | Obligatorio. FK `persona_natural`: debe existir, ser persona natural y estar activo al asignarlo o cambiarlo |
| bpin | VARCHAR(20) | Opcional, solo dígitos (se quitan los espacios). No es único |
| activo | BOOLEAN | `true` al crear. Inactivo: no se ofrece para contratos nuevos; los existentes lo conservan |

`ProyectoEntity` implementa `Persistable`: con la llave asignada a mano, `save()` haría merge y crear un código repetido sobrescribiría el proyecto existente. Así siempre inserta, y el servicio responde 409 si el código ya existe.

**`rubro_presupuestal`**: código de afectación presupuestal (dominio `rubro`).

| Campo | Tipo | Llave / regla |
|---|---|---|
| id | BIGINT | PK |
| codigo | VARCHAR(40) | Único (`uk_rubro_presupuestal_codigo`). Texto, no número: conserva ceros a la izquierda, puntos y guiones; números y letras separados por `.` o `-`, sin espacios. No se puede cambiar si ya hay contratos que lo usan |
| nombre | VARCHAR(300) | Obligatorio. Es la **dependencia de afectación** del contrato. Puede repetirse entre rubros |
| activo | BOOLEAN | Inactivo: no se ofrece para contratos nuevos; los existentes lo conservan |

- **El nombre del rubro es la "dependencia de afectación".** En el libro de Excel, la columna "DEPENDENCIA AFECTACIÓN PRESUPUESTAL" de cada contrato es `BUSCARV(código; CONTROL!A102:B283; 2)`, es decir, el texto del rubro (rango con nombre `Control_Dependencia_Afectacion`). No es una fila de la tabla `dependencia` (esas están en `Control_Dependencias`, CONTROL!C19:C100), por eso el rubro no tiene `dependencia_id`. Tampoco se guarda `codigo_ordenado`: la columna C del Excel es solo la lista ordenada, y el orden lo da la API.
- Orden de los listados: por longitud del código y luego por valor (orden numérico para códigos de solo dígitos), igual que la lista ordenada del Excel: 1031 antes que 1027008.
- "Ya hay contratos que lo usan" lo responde `UsoRubroChecker`, que consulta `contrato_presupuesto.rubro_id`. El dominio de contratos valida el rubro con `IRubroServicio.obtenerRubroValido(id, actual)`.
- Carga inicial (`data.sql`, ids 1 a 51): los 51 rubros de la hoja CONTROL (filas 102 a 152). El rango con nombre `Control_AfectacionPresupuestal_Depen` (A102:B283) reserva 182 filas, pero las 131 restantes están vacías y no se cargan. Los códigos venían guardados como números en el Excel (`1052002.0`, `9.011044001E9`) y se cargan como texto exacto; ninguno trae puntos, guiones ni ceros a la izquierda. Limpieza: espacios sobrantes y comillas envolventes o sueltas al final (filas 109, 111 y 115); las tildes faltantes en nombres de proyectos no se corrigen porque son nombres oficiales del sistema financiero.

**`dependencia`**

| Campo | Tipo | Llave / regla |
|---|---|---|
| id | BIGINT | PK |
| nombre | VARCHAR(200) | Único (sin distinguir mayúsculas ni tildes, por la collation). Se guarda tal como se escribe, con tildes: ya no se pasa a mayúsculas |
| activo | BOOLEAN | |

- Carga inicial (`data.sql`, ids 1 a 55): la lista de 55 dependencias entregada por la VRI (facultades y posgrados, rectoría y vicerrectorías, divisiones, oficinas, áreas, centros y otras unidades), con los nombres tal como vienen en esa lista. Las divisiones, oficinas y áreas van sin anteponer el tipo ("de Admisiones", "Jurídica", "de Desarrollo Editorial"). El id 1 es "Vicerrectoría de Investigaciones".
- No se usó la lista `Control_Dependencias` del Excel (CONTROL!C19:C100): mezcla códigos numéricos y nombres.

### 2. Usuarios y abogados

**`usuario`**: cuenta de acceso (Google, sin contraseña).

| Campo | Tipo | Llave / regla |
|---|---|---|
| id | BIGINT | PK |
| google_id | VARCHAR(64) | Único, se llena en el primer ingreso |
| correo | VARCHAR(120) | Único, solo `@unicauca.edu.co` |
| nombre | VARCHAR(150) | |
| rol | VARCHAR(20) | ADMIN, ABOGADO, VICERRECTOR |
| activo | BOOLEAN | |

**`abogado`**: datos profesionales del abogado.

| Campo | Tipo | Llave / regla |
|---|---|---|
| id | BIGINT | PK |
| usuario_id | BIGINT | FK única a `usuario` |
| tipo_identificacion_id | BIGINT | FK `catalogo_item` (TIPO_IDENTIFICACION) |
| numero_documento | VARCHAR(20) | Único |
| nombres | VARCHAR(100) | |
| apellidos | VARCHAR(100) | |
| correo_institucional | VARCHAR(120) | |
| telefono | VARCHAR(20) | |
| tarjeta_profesional | VARCHAR(40) | |
| cargo | VARCHAR(120) | |
| tipo_vinculacion | VARCHAR(20) | PLANTA, CONTRATISTA |
| dependencia_id | BIGINT | FK `dependencia` |
| fecha_ingreso | DATE | |
| activo | BOOLEAN | |

### 3. Contrato

El dominio de contratos se construye por fases: **1** `contrato`, `contrato_presupuesto` y `contrato_observacion` (hecha); **2** detalle (CDP, RP, UNSPSC, seguimiento, modificaciones, pagos, pólizas) y los campos calculados (hecha); **3** `contrato_sireci` (solo los campos del F5.2, hecha), `publicacion_secop` y `documento_expediente`; **4** reporte SIRECI F5.2 (hecho, dominio `reportesireci`).

**`contrato`**: centro del modelo (dominio `contrato`).

| Campo | Tipo | Llave / regla |
|---|---|---|
| id | BIGINT | PK autoincremental |
| serie_id | BIGINT | FK `serie_documental`. Se copia de la serie del tipo al crear y no cambia |
| anio | SMALLINT | Año de la vigencia, entre 2000 y 2100. Al crear: año actual o hasta `vri.contrato.anios-atras` anteriores (por defecto 1). No cambia después de crear |
| consecutivo | INT | Lo asigna `generarNumero` al crear (o lo trae el contrato migrado). No cambia. **Único junto con serie y año** (`uk_contrato_numero`). Nulo solo en un contrato con número heredado |
| numero_heredado | VARCHAR(60) | Solo contratos migrados con un número de otro formato. Único cuando tiene valor (`uk_contrato_numero_heredado`). No se cambia después de crear |
| tipo_contrato_id | BIGINT | FK `tipo_contrato`, activo al crear. No cambia (el número depende de su serie) |
| estado | VARCHAR(20) | EN_TRAMITE, SUSCRITO, EN_EJECUCION, SUSPENDIDO, TERMINADO, LIQUIDADO, ANULADO. Lo calcula el sistema (ver "Ciclo de vida") |
| responsable_id | BIGINT | FK `abogado`, obligatorio. `IAbogadoServicio.obtenerAbogadoValido(id, actual)` |
| clase_contrato_id | BIGINT | FK `clase_contrato` |
| otra_clase | VARCHAR(150) | Obligatoria solo si la clase es 30 OTROS (`esOtros()`); vacía en cualquier otra |
| objeto | VARCHAR(390) | Obligatorio |
| contratista_id | BIGINT | FK `tercero` (natural o jurídica). `ITerceroServicio.obtenerTerceroValido(id, actual, rol)` |
| ordenador_gasto_id | BIGINT | FK `ordenador_gasto` (el periodo). La fecha de suscripción debe caer dentro del periodo |
| tipo_seguimiento_id | BIGINT | FK `catalogo_item` (TIPO_SEGUIMIENTO) |
| valor_sin_iva | DECIMAL(18,2) | ≥ 0 |
| iva | DECIMAL(18,2) | ≥ 0 |
| plazo_dias | INT | > 0 |
| numero_pagos | INT | 0 a 999. Tope de los pagos: no se registran más de N, y con nulo o 0 ninguno. No baja de los pagos ya registrados. El acta final exige los N pagos registrados |
| fecha_suscripcion | DATE | Dentro del año del contrato. Exige el contrato completo |
| fecha_inicio | DATE | Exige fecha de suscripción y no es anterior a ella |
| fecha_terminacion_pactada | DATE | La que pactan el acta de inicio y las prórrogas; la escribe el abogado. Exige fecha de inicio y no es anterior a ella. Es la que reporta el SIRECI (columna AO). El resumen sugiere `fechaTerminacionPactadaSugerida` = inicio + plazo total en meses comerciales de 30 días (coincide con 117 de 145 contratos del F5.2 de la VRI; el dato oficial es el guardado) |
| fecha_terminacion | DATE | La real. Exige fecha de inicio y no es anterior a ella |
| fecha_acta_final | DATE | Exige fecha de terminación y no es anterior a ella |
| motivo_anulacion | VARCHAR(390) | Solo en ANULADO |
| fecha_anulacion | DATE | Solo en ANULADO |

- **El número no se guarda**: `ContratoEntity.getNumero()` lo arma con el código de la serie y el consecutivo ("6.1-17.13/023"), o devuelve el `numero_heredado` si lo tiene. Se repite entre años (cada año el consecutivo vuelve a 1), por eso la llave única es (serie, año, consecutivo) y el SIRECI antepone `AN25-` a los de años anteriores.
- **Creación** (solo ABOGADO, a su nombre): llegan `tipoContratoId`, `anio`, `responsableId` y `objeto`; el resto es opcional. El servicio valida todo y pide el número al final (`generarNumero`, en la misma transacción) para bloquear el consecutivo el menor tiempo posible; si algo falla, el número no se consume. Probado con creaciones simultáneas en H2 y MySQL.
- **Actualización** (`PUT`): formulario completo (lo que no se envía queda vacío). `tipoContratoId` y `anio` son opcionales y, si vienen distintos, 400. Una relación que no cambia no se vuelve a validar; una que cambia debe estar activa.
- **No cambian después de crear**: serie, año, consecutivo y tipo.
- **Aviso de posible fraccionamiento**: la respuesta trae `advertencias` si el contratista tiene otro contrato no anulado en el mismo año. No bloquea.
- El valor inicial (valor sin IVA + IVA) se calcula en la entidad y la API lo devuelve.

**`contrato_presupuesto`**: 1:1 con contrato.

| Campo | Tipo | Llave / regla |
|---|---|---|
| contrato_id | BIGINT | PK y FK `contrato` |
| rubro_id | BIGINT | FK `rubro_presupuestal` (el código y la dependencia de afectación salen del rubro) |
| proyecto_id | INT | FK `proyecto` |
| paa | VARCHAR(40) | Código del plan anual de adquisiciones |
| fuente_financiacion_id | BIGINT | FK `catalogo_item` (FUENTE_FINANCIACION) |
| recursos_de_convenio | BOOLEAN | Si es verdadero exige entidad financiadora |
| entidad_financiadora_id | BIGINT | FK `tercero` (con NIT y DV) |
| dependencia_solicitante_id | BIGINT | FK `dependencia` |
| naturaleza_gasto | CHAR(3) | I o SPI |
| tipo_anticipo_id | BIGINT | FK `catalogo_item` (TIPO_ANTICIPO) |
| valor_anticipo | DECIMAL(18,2) | 0 si "No pactados" (código `NO_PACTADO`); en otro caso mayor que 0 y no mayor que el 50 % del valor inicial. Sin tipo de anticipo no admite valor |
| fecha_certificacion_pago | DATE | La llena el ADMIN (cierre) |

- Se crea vacía junto con el contrato (PK = `contrato_id`, `@MapsId`) y viaja dentro del contrato en la API (`presupuesto`).
- **El porcentaje de anticipo no se guarda**: valor del anticipo × 100 ÷ valor inicial, 2 decimales.
- `recursos_de_convenio` verdadero exige `entidad_financiadora_id` y que el tercero tenga NIT (tiene DV); falso o nulo la deja vacía.

**`contrato_observacion`**: observaciones sobre un campo del contrato. Las agrega y las resuelve el administrador financiero (ADMIN); el abogado responsable las lee para corregir.

| Campo | Tipo | Llave / regla |
|---|---|---|
| id | BIGINT | PK |
| contrato_id | BIGINT | FK `contrato` |
| campo | VARCHAR(40) | Código de `CampoContrato` (OBJETO, VALOR_SIN_IVA, RUBRO...). La lista con etiquetas la da `GET /api/contratos/campos` |
| texto | VARCHAR(390) | Obligatorio |
| autor_id | BIGINT | FK `usuario`: el usuario autenticado |
| resuelta | BOOLEAN | Falso al crear |
| resuelta_en | DATETIME | |
| respuesta | VARCHAR(390) | Opcional: cómo se atendió |
| resuelta_por_id | BIGINT | FK `usuario`: el usuario autenticado |

- No se editan ni se borran: se resuelven una sola vez (400 la segunda) y, si el problema sigue, se agrega otra. Así queda el historial.
- Un contrato anulado no admite observaciones nuevas; las suyas se pueden leer y resolver.
- "Con observaciones" en los filtros significa **con observaciones pendientes**.

**`contrato_sireci`**: 1:1 con contrato, campos que solo pide el SIRECI (dominio `reportesireci`). Se crea la primera vez que se guardan (`GET/PUT /api/contratos/{id}/sireci`; ADMIN y el abogado responsable; un contrato anulado no se modifica).

| Campo | Tipo | Llave / regla |
|---|---|---|
| contrato_id | BIGINT | PK y FK `contrato` |
| observaciones_sireci | VARCHAR(390) | Columna AU del F5.2. Distintas de `contrato_observacion`, que son notas internas por campo |
| veces_reportado_previas | INT | Veces que el contrato se reportó antes de existir el sistema (contratos migrados). 0 por defecto |

Previstos y aún sin construir, hasta que la VRI confirme sus valores: regimen, multiples_contratistas, genera_derivada, numero_derivado, contratista_derivado_id, requiere_poliza, vigencia_poliza, tipo_gasto, origen_presupuesto, origen_recursos, valor_recursos_propios, valor_otros_recursos, moneda (COP) y aclaraciones.

### 4. Detalle del contrato (1 contrato : N filas)

Todas tienen `id BIGINT` PK y `contrato_id BIGINT` FK `contrato`.

| Tabla | Campos propios | Reglas |
|---|---|---|
| `contrato_cdp` | numero_cdp VARCHAR(40), valor DECIMAL(18,2), fecha DATE | Número obligatorio, en mayúsculas y único por contrato. Valor (> 0) y fecha opcionales: los contratos migrados del Excel solo traen el número |
| `contrato_rp` | numero_rp VARCHAR(40), valor DECIMAL(18,2), fecha DATE | Igual que el CDP. La suscripción exige al menos un CDP y el inicio al menos un RP; no se borra el único si el contrato ya está suscrito (CDP) o tiene inicio (RP). CDP y RP comparten la clase `DocumentoPresupuestalEntity` (`@MappedSuperclass`) |
| `contrato_unspsc` | codigo_unspsc VARCHAR(10) | 8 dígitos (se quitan los espacios). Único por contrato. La suscripción exige al menos uno; no se quita el único de un contrato suscrito. No se corrige: se quita y se agrega |
| `contrato_seguimiento` | rol VARCHAR(15) (SUPERVISOR, INTERVENTOR), tercero_id BIGINT FK `tercero`, desde DATE, hasta DATE | Debe cuadrar con el tipo de seguimiento; `hasta` nulo = vigente. Supervisor: persona natural; interventor: natural o jurídica. Dos periodos del mismo rol no se cruzan (409): para cambiar de supervisor se cierra el actual (`PATCH /cerrar`) y se agrega el nuevo. Con el contrato suscrito, `desde` no es anterior a la suscripción |
| `modificacion` | tipo_adicion_id BIGINT FK `catalogo_item` (TIPO_ADICION), valor DECIMAL(18,2), dias INT, fecha DATE, documento VARCHAR(200), observacion VARCHAR(390) | Solo en contratos suscritos; fecha no anterior a la suscripción. VALOR exige valor y no lleva días; TIEMPO exige días y no lleva valor; VALOR_TIEMPO exige los dos; SIN_ADICION no se registra. La suma de las adiciones en valor no supera el 50 % del valor inicial |
| `pago` | numero SMALLINT, valor DECIMAL(18,2), fecha DATE, registrado_por BIGINT FK `usuario` | El número lo asigna el sistema, consecutivo desde 1 y único por contrato; no pasa de `numero_pagos` (sin número de pagos pactados no se registra ninguno). Solo con fecha de inicio, y la fecha del pago entre el inicio y el fin de la ejecución: la fecha de terminación o, si no hay, la terminación estimada (inicio + plazo total − 1, con las adiciones en tiempo). Con el plazo cumplido no se registran pagos posteriores; si se amplió el plazo, primero va la adición en tiempo. Solo el **último** pago se corrige o se borra. Con el contrato LIQUIDADO (a hoy) no se crean, corrigen ni borran pagos; con el acta final registrada pero futura, el último pago no se borra. `registrado_por` = el usuario autenticado. Solo ADMIN |
| `poliza` | numero VARCHAR(40), aseguradora_id BIGINT FK `catalogo_item` (ASEGURADORA), vigencia_hasta DATE, tipo_garantia_id BIGINT FK `tipo_garantia`, riesgo_asegurado_id BIGINT FK `riesgo_asegurado` | Número en mayúsculas y único por contrato. Tipo de garantía y riesgos asegurados son opcionales (las pólizas anteriores no los tienen); un id que no existe da 400 y los riesgos no admiten el 99999998 (400). Los valida `ITipoGarantiaServicio.obtenerTipoGarantiaValido` e `IRiesgoAseguradoServicio.obtenerRiesgoValido` |

- Las filas se pueden borrar para corregir errores (CDP, RP, UNSPSC, pólizas, modificaciones y el último pago); la auditoría (fase 3) dejará la traza. Los periodos de seguimiento no se borran: se cierran.
- Un contrato anulado no admite cambios en su detalle (400); se puede leer. Uno suspendido tampoco (409), salvo las modificaciones (otrosí).
- **Bloqueo**: pagos, modificaciones y los cambios del contrato (`PUT`, cierre) bloquean la fila del contrato (`ContratoRepositorio.bloquear`, `SELECT … FOR UPDATE` sobre una fila que existe). Así dos pagos simultáneos no reciben el mismo número ni dejan el saldo negativo. Probado con pagos simultáneos en H2 y en MySQL.
- **CHECK de los enums**: Hibernate crea un CHECK con los valores de cada enum al crear la tabla y, con `ddl-auto=update`, no lo actualiza si el enum crece. Agregar un valor a un enum guardado exige actualizar o quitar su CHECK en las bases existentes. `db/migracion-manual/2026-11-27-contrato-detalle.sql` quita el de `contrato_observacion.campo` (`CampoContrato` ganó los campos del detalle); ya se aplicó a la base de desarrollo. `db/migracion-manual/2026-12-08-estado-suspendido.sql` quita el de `contrato.estado` (`EstadoContrato` ganó SUSPENDIDO); ya se aplicó a la base de desarrollo.
- `db/migracion-manual/2026-12-09-numero-heredado.sql` deja `contrato.consecutivo` admitiendo nulos (`ddl-auto=update` no relaja un NOT NULL) y agrega `numero_heredado` con su llave única si faltan; se puede correr más de una vez. Ya se aplicó a la base de desarrollo.

**`suspension_contrato`**: periodos en que el contrato está suspendido (dominio `suspension`, N:1 con contrato).

| Campo | Tipo | Llave / regla |
|---|---|---|
| id | BIGINT | PK |
| contrato_id | BIGINT | FK `contrato` |
| fecha_inicio | DATE | Obligatoria, no anterior al inicio del contrato |
| fecha_fin | DATE | Obligatoria, ≥ fecha_inicio. Ambas fechas se incluyen en el periodo |
| motivo | VARCHAR(390) | Opcional |
| estado_anterior | VARCHAR(20) | Estado del contrato al empezar la suspensión; lo llena el sistema. Vacía mientras no ha empezado |

Quién y cuándo la registró: `creado_por` y `creado_en`. Reglas en "Suspensiones".

### 5. Expediente, reportes y auditoría

**`documento_expediente`**: lista de chequeo para SECOP.

| Campo | Tipo | Llave / regla |
|---|---|---|
| id | BIGINT | PK |
| contrato_id | BIGINT | FK `contrato` |
| tipo | VARCHAR(20) | FOR38_45, CDP, MATRIZ_RIESGO, PROPUESTA, CONTRATO, RDP, GARANTIA, AG, DS, AI, AL. Único junto con contrato |
| entregado | BOOLEAN | |
| escaneado | BOOLEAN | |
| fecha | DATE | |
| archivo_url | VARCHAR(500) | |

**`publicacion_secop`**: 1:1 con contrato.

| Campo | Tipo | Llave / regla |
|---|---|---|
| contrato_id | BIGINT | PK y FK `contrato` |
| proceso_creado | BOOLEAN | |
| fecha_creacion | DATE | |
| publicado | BOOLEAN | |
| fecha_publicacion | DATE | |
| url | VARCHAR(500) | Enlace al proceso en SECOP II |

**`reporte_sireci_contrato`**: un contrato reportado en un periodo (año y mes) del formulario 424 F5.2 "Gestión contractual", con la fila tal como se generó (dominio `reportesireci`). No hay tabla `reporte_sireci`: el periodo es (anio, mes). El reporte es mensual: la columna F del formulario de la VRI cuenta meses.

| Campo | Tipo | Llave / regla |
|---|---|---|
| id | BIGINT | PK |
| contrato_id | BIGINT | FK `contrato`. Único junto con anio y mes (`uk_reporte_sireci_contrato_periodo`) |
| anio | SMALLINT | |
| mes | TINYINT | 1 a 12 |
| fecha_corte | DATE | Último día del mes: los avances programados se calculan a esta fecha |
| fecha_generacion | DATETIME | |
| posicion | INT | Orden de la fila en el reporte (año, serie y consecutivo del contrato) |
| numero_reportado … observaciones | | Las 47 columnas A a AU (`FilaF52`, embebida; contratista, interventor y supervisor con `IdentificacionSireci`): textos con código del SIRECI, documentos, DV, valores, fechas y avances. Se guardan para que el Excel de un periodo salga siempre igual a lo generado |

- **Qué contratos entran**: suscritos hasta la fecha de corte, no anulados y sin acta final antes del primer día del mes (el liquidado en el mes se reporta ese mes por última vez).
- **Columnas calculadas al generar**: A = el `numero_heredado` tal cual si lo tiene (sin prefijo: así lo conoce la Contraloría); si no, el número con prefijo `AN25-` si el contrato es de un año anterior al del reporte (también los migrados con consecutivo); F = `veces_reportado_previas` + periodos anteriores generados + 1, en letras ("1 PRIMER VEZ", "45 CUARENTA Y CINCO VECES", `comun/utilidades/NumeroEnLetras`); K "1 SI"/"2 NO"; M, R, Y y AE: DV DIAN también para cédula y RUT (no se guarda en el tercero), escrito "2 DV 1" (código = DV + 1); N desde la naturaleza del tercero (catálogo NATURALEZA); V a AG: interventor y supervisor vigentes al corte (o el último antes), y si no hay, "5 NO SE TIENE ESTE TIPO DE SEGUIMIENTO EN EL CONTRATO"; AK desde las modificaciones (catálogo TIPO_ADICION); AO = `fecha_terminacion_pactada` o, si falta, la sugerida con un aviso en `advertencias` (es una fecha planeada: se reporta aunque sea posterior al corte); AQ a AT a la fecha de corte.
- **Todo a la fecha de corte**: el periodo muestra el contrato como estaba el último día del mes, sin importar el día en que se genere (`ResumenContratoServicio.resumenesAlCorte`). Solo cuentan los pagos y las adiciones con fecha hasta el corte (AK a AM y avances reales); una terminación posterior al corte no pone el avance programado en 100; AN (inicio) y AP (liquidación) van vacías si son posteriores al corte. El expediente y los listados siguen usando todo lo registrado, a hoy.
- **Regenerar**: volver a generar un periodo reemplaza sus filas. Solo se puede generar el último periodo o uno nuevo (400 si ya hay uno posterior, porque cambiaría la columna F de los siguientes) y nunca un mes futuro.
- **Excel**: JasperReports 7 (`jasperreports` + `jasperreports-jdt`, que compila las expresiones sin `javac`, porque la imagen de Docker es un JRE). Plantilla `src/main/resources/reportes/sireci-f52.jrxml` (formato de Jaspersoft Studio 7): fila 1 vacía combinada, fila 2 códigos de columna (4, 8, 9… 180), fila 3 encabezados, datos desde la fila 4, igual que el formulario. `GeneradorExcelSireci` la compila al primer uso y la llena con las `FilaF52` guardadas; las opciones del Excel (nombre de la hoja, tipos de celda, documentos de solo dígitos como número, fila inmovilizada, `keep.full.text` para no recortar textos) son propiedades de la plantilla.

**`auditoria`**

| Campo | Tipo | Llave / regla |
|---|---|---|
| id | BIGINT | PK |
| tabla | VARCHAR(60) | |
| registro_id | VARCHAR(40) | |
| accion | VARCHAR(10) | CREAR, EDITAR, ANULAR, ELIMINAR |
| usuario_id | BIGINT | FK `usuario` |
| fecha | DATETIME | |
| cambios | JSON | Valores antes y después |

El consolidado anual, la plantilla SECOP y el archivo SIRECI se generan con consultas sobre este modelo.

## Migración y calidad de datos

La carga inicial desde el Excel debe limpiar: CDP, RP y UNSPSC con varios valores y separadores en una celda; textos inconsistentes (aseguradoras, "VICERECTOR"/"VICERRECTOR"); fechas inválidas en CONTRATISTAS; fórmulas `#REF!` en FIN I–IV TRIM; datos de TRIMESTRES y CONTRATOS 2025 que vienen de hojas externas no disponibles; y la hoja CONVENIOS, que hoy no entra al consolidado.

## Preguntas abiertas con el equipo VRI

- Significado de AG, DS, AI, AL (se supone aprobación de garantía, designación de supervisor, acta de inicio, acta de liquidación) y de FOR 38 / FOR 45.
- Valores válidos de RÉGIMEN y ESTADO del SIRECI.
- Si los convenios usan el mismo sistema y flujo.
- Si el sistema asigna el número automáticamente.
- Cómo distinguir avance programado del real (hoy usan la misma fórmula).
- Si los días de suspensión deben descontarse del avance físico programado: hoy cuentan los días de calendario desde el inicio, también los suspendidos (normalmente el otrosí amplía el plazo y eso corrige el porcentaje).
- Confirmar que el SIRECI F5.2 es mensual (el diccionario dice mensual y la columna F del formulario cuenta meses; el sistema lo genera por mes).
- Formato del número de contratos de años anteriores en la columna A: el sistema usa el prefijo `AN25-`, pero el formulario de la VRI trae los de 2024 sin prefijo y los de 2022 con sufijo ("6.1-31.5/412-2022").
- Nombre completo de los rubros 9011141 y 9011044001: en el Excel ambos dicen "Servicios prestados a Empresas y", que parece truncado.
- Dependencias que podrían ser la misma (se cargaron todas activas): "Facultad de Ciencias Agrarias" y "Facultad de Ciencias Agropecuarias"; "de Admisiones" y "Admisiones y Registro"; "de Salud Ocupacional" y "de Seguridad y Salud en el Trabajo"; "de Gestión del Talento Humano" y "Recursos Humanos - Pensiones". Si alguno es un nombre anterior, conviene inactivarlo (sirve para migrar contratos viejos sin ofrecerse en selectores).
- Ordenadores del gasto: fechas reales de cada periodo (el Excel no las trae; los 2 de 2026 se cargaron desde 2026-01-01 por confirmar, y los otros 7 sin periodo); si el Vicerrector de Investigaciones firma por delegación del Rector y con qué resolución; de qué vicerrectoría eran encargados los dos "Vicerrector (E)" (Alejandro Toledo Tovar y Juan Carlos Casas Zapata); y quién firmó el contrato 6.1-17.13/093, que en el consolidado no tiene ordenador.

## Estructura del código

Paquete raíz `co.edu.unicauca.contratacionvri`. Dominios actuales: `abogado`, `usuario`, `catalogo` (tablas `catalogo` y `catalogo_item`), `dependencia`, `tercero`, `proyecto`, `tipocontrato` (series documentales, tipos de contrato y consecutivos), `clasecontrato` (clases SIRECI), `rubro` (rubros presupuestales), `ordenador` (ordenadores del gasto) `contrato` (contrato, presupuesto y observaciones), `suspension` (suspensiones del contrato y el estado SUSPENDIDO), `reportesireci` (`contrato_sireci`, `reporte_sireci_contrato` y el Excel del F5.2) `estadisticas` (conteos de contratos, sin tablas propias) y `garantia` (`tipo_garantia` y `riesgo_asegurado`, listas del SIRECI para las pólizas). Además, `seguridad` (inicio de sesión y usuario autenticado; ver "Autenticación y autorización"). Cada dominio tiene tres capas:

```
<dominio>/
  controladores/            @RestController en /api/<dominio-plural>
  fachadaServicios/
    DTOPeticion/            lo que envía el cliente, con validaciones jakarta
    DTORespuesta/           lo que devuelve la API
    servicios/              interfaz I<Dominio>Servicio + <Dominio>ServicioImpl
  accesoADatos/
    modelos/                entidades JPA (<Dominio>Entity) y enumerados
    repositorios/           interfaces JpaRepository
```

- Mapeo entidad ↔ DTO con ModelMapper (`configuracion/ConfiguracionModelMapper`, coincidencia estricta).
- Errores: `excepciones/ControladorExcepciones` devuelve siempre `ErrorRespuesta` (codigoError, mensaje, codigoHttp, url, metodo, fecha, errores por campo). Lanzar `EntidadNoExisteException` (404), `EntidadYaExisteException` (409), `ReglaNegocioException` (400) o `ContratoSuspendidoException` (409, `GC-0013`) desde los servicios.
- Las entidades de negocio extienden `comun/accesoADatos/EntidadAuditable`, que trae `creado_en/por` y `actualizado_en/por` llenados por JPA Auditing (`configuracion/ConfiguracionAuditoria`); `*_por` es el id del usuario autenticado (nulo fuera de una petición, p. ej. en la carga inicial).
- Relaciones entre dominios: el DTOPeticion recibe el id (`usuarioId`, `dependenciaId`…); el servicio la valida con el método `obtener…Valido` del servicio del otro dominio (existe, está activa, pertenece al catálogo correcto) y la asigna. ModelMapper no copia relaciones: en el TypeMap de la petición se hacen `skip` de los setters de relación. Al actualizar, solo se exige que esté activo un valor que cambia.
- Textos: Jackson normaliza todo texto al leer el JSON, antes de `@Valid` (`configuracion/ConfiguracionJackson`): recorta, colapsa espacios horizontales repetidos y convierte `""` en `null`; en los números quita los ceros decimales (`1500000.00` → `1500000`). Cada servicio termina la limpieza con `comun/utilidades/Textos` (correos en minúsculas; documentos y códigos en mayúsculas). Los nombres que se muestran al usuario y en reportes (dependencias, tipos de contrato, clases SIRECI, rubros, terceros, proyectos) se guardan tal como se escriben, con tildes; la collation evita duplicados por mayúsculas o tildes.
- Búsquedas paginadas: devuelven `comun/fachadaServicios/PaginaRespuesta` (contenido, pagina, tamanio, totalElementos, totalPaginas, primera, ultima), con parámetros `pagina` (desde 0) y `tamanio` (1 a 100) y orden fijo definido por el servicio. Los comodines de LIKE del usuario se escapan con `!`.
- Abogados: `GET /api/abogados?activo=`, `GET/PUT /api/abogados/{id}`, `POST /api/abogados` y `PATCH /{id}/estado` (escribir, solo ADMIN). `PUT /api/abogados/yo` (solo ABOGADO): el abogado de la sesión cambia su `correoInstitucional`, `telefono` y `tarjetaProfesional` (formulario completo: lo que no se envía queda vacío) y recibe su ficha; 403 si su usuario no tiene ficha de abogado, 400 si está inactiva. El abogado se busca por el usuario autenticado en cada petición.
- Proyectos: `POST /api/proyectos` (con `idProyecto`), `GET/PUT /api/proyectos/{idProyecto}` (un `idProyecto` distinto en el cuerpo da 400), `PATCH /{idProyecto}/estado`, `GET /api/proyectos?id=&nombre=&director=&activo=&pagina=&tamanio=` y `GET /api/proyectos/activos?texto=` para selectores. Los demás dominios validan un proyecto con `IProyectoServicio.obtenerProyectoValido(id, exigirActivo)`.
- Personas naturales asignadas (representante legal, director, y luego supervisor o contratista): validar con `ITerceroServicio.obtenerPersonaNaturalValida(id, actual, rol)`.
- Terceros: `POST/PUT /api/terceros/naturales[/{id}]` y `/api/terceros/juridicas[/{id}]` con DTOs distintos; `GET /api/terceros/{id}` devuelve la forma según la naturaleza; `GET /api/terceros?documento=&nombre=&naturaleza=&activo=&pagina=&tamanio=`.
- Tipos de contrato (dominio `tipocontrato`): `GET/POST /api/series-documentales`, `GET/PUT /api/series-documentales/{id}`, `PATCH /{id}/estado`, `GET /api/series-documentales/{id}/consecutivos/{anio}` (último número y siguiente; 0 si no hay números, no 404), `GET /api/series-documentales/consecutivos/{anio}?activo=` (el de todas las series del año en una lista, en orden de código; las que no tienen números salen con 0; sin `activo` trae también las inactivas); `GET/POST /api/tipos-contrato?activo=&serieId=`, `GET/PUT /api/tipos-contrato/{id}`, `PATCH /{id}/estado` y `GET /api/tipos-contrato/activos` para selectores (tipo activo con serie activa). `generarNumero` no tiene endpoint: lo usa el dominio de contratos.
- Tipos de garantía y riesgos asegurados (solo lectura, todos los roles): `GET /api/tipos-garantia` (los 6, por código), `GET /api/riesgos-asegurados` (los 54 que se escogen, sin el 99999998, por código) y `GET /{id}` de cada uno (404 si no existe; el de riesgos también devuelve el 99999998). Cada fila trae `id`, `codigo`, `nombre` y `etiqueta`. Las pólizas (`/api/contratos/{id}/polizas`) reciben `tipoGarantiaId` y `riesgoAseguradoId` opcionales (el PUT es un formulario completo: si no vienen, quedan vacíos) y responden además `tipoGarantiaEtiqueta` y `riesgoAseguradoEtiqueta`.
- Clases de contrato SIRECI: `GET /api/clases-contrato?ambito=&activo=` (con `activo=true` para selectores; orden por ámbito y código), `GET/PUT /api/clases-contrato/{id}` (PUT solo cambia el nombre; un código o ámbito distinto en el cuerpo da 400), `POST /api/clases-contrato` y `PATCH /{id}/estado`.
- Rubros presupuestales: `GET /api/rubros?texto=&activo=&pagina=&tamanio=` (`texto` = prefijo del código o contenido del nombre; con `activo=true` para selectores; orden numérico por código), `GET/PUT /api/rubros/{id}` (el código no cambia si hay contratos: 400; si choca con otro: 409), `POST /api/rubros` y `PATCH /{id}/estado`. Respuesta con `codigo`, `nombre`, `etiqueta` ("1052002 - Museo de Historia Natural") y `codigoEditable`.
- Contratos: `POST /api/contratos`, `POST /api/contratos/migrados` (ver "Numeración"), `GET/PUT /api/contratos/{id}`, `PATCH /{id}/cierre`, `PATCH /{id}/anular` con `{"motivo": ...}`, `GET /api/contratos?numero=&anio=&estado=&tipoContratoId=&claseContratoId=&responsableId=&contratista=&texto=&pagina=&tamanio=` (`numero` completo, solo el consecutivo, solo la serie o parte del número heredado; `contratista` = prefijo del documento o parte del nombre; `texto` = parte del objeto o del número heredado; orden: año y consecutivo descendentes) y `GET /api/abogados/{abogadoId}/contratos?inicioDesde=&inicioHasta=&terminacionDesde=&terminacionHasta=&conObservaciones=&estado=&anio=&pagina=&tamanio=` (vive en el dominio contrato; 404 si el abogado no existe; un rango invertido da 400). Las filas traen `observacionesPendientes`.
- Detalle del contrato (`ContratoDetalleRestController`, bajo `/api/contratos/{id}`): `/cdp` y `/rp` (GET, POST, PUT y DELETE `/{filaId}`), `/unspsc` (GET, POST, DELETE), `/polizas` (GET, POST, PUT, DELETE), `/seguimientos` (GET, POST, PUT `/{filaId}`, PATCH `/{filaId}/cerrar` con `{"hasta"}`), `/modificaciones` (GET, POST, PUT, DELETE), `/pagos` (GET, POST sin número, PUT y DELETE solo del último) y `GET /resumen` (solo los calculados). `GET /api/contratos/{id}` trae el bloque `resumen`; las filas de los listados traen `valorFinal`, `saldo`, `avanceFisicoReal` y `avancePresupuestalReal`. Borrar responde 204.
- Observaciones: `GET /api/contratos/campos`, `POST /api/contratos/{id}/observaciones` con `{"campo", "texto"}`, `GET /api/contratos/{id}/observaciones?campo=&resuelta=` (la más reciente primero), `PATCH /{id}/observaciones/{obsId}/resolver` con `{"respuesta"}` opcional y `GET /{id}/observaciones/conteo` (`total`, `pendientes` y `porCampo` en el orden del formulario). `GET /api/contratos/observaciones-pendientes/por-tipo` (pantalla de inicio): por tipo de contrato, `tipoContratoId`, `tipoContratoNombre`, `serieCodigo`, `pendientes` y `contratos` con pendientes; solo los tipos con alguna, más pendientes primero; al abogado, solo las de sus contratos.
- Estadísticas (dominio `estadisticas`, solo GET, para ADMIN, ABOGADO y VICERRECTOR): conteos de contratos bajo `/api/estadisticas/contratos`. `GET /por-fuente-financiacion?anio=` (`anio`, `totalContratos`, `sinFuente` y `fuentes`: todas las fuentes del catálogo FUENTE_FINANCIACION, también con 0); `GET /por-estado?suscripcionDesde=&suscripcionHasta=` (los 6 estados sin ANULADO, también con 0, y `total`); `GET /por-proyecto?anio=` (`anio`, `totalContratos`, `sinProyecto` y `proyectos`: solo los que tienen contratos, de más a menos); `GET /por-proyecto/{idProyecto}?anio=` (`id`, `nombre`, `cantidad`; 0 si no tiene, 404 si no existe); `GET /por-terminacion-pactada?desde=&hasta=` y `GET /por-terminacion?desde=&hasta=` (`cantidad` y `contratos`: `id`, `numero`, `anio`, `estado`, `objeto`, `contratista` y `fecha`, ordenados por la fecha, para listar «los que vencen este mes» y enlazar al expediente). **No cuentan los anulados** (números que no se usaron, aunque alcanzaran a tener fuente, proyecto o fechas). `anio` (opcional, 2000 a 2100; si no viene, todos los años) filtra por la vigencia del contrato; en el repositorio se pasa 0 para «todos» (`TODOS_LOS_ANIOS`) porque H2 no infiere el tipo de un parámetro nulo. El abogado ve los de todos (no solo los suyos). Las fechas son obligatorias (AAAA-MM-DD), los rangos incluyen ambos extremos y uno invertido da 400 con el error en `errores.hasta` (o `errores.suscripcionHasta`). El repositorio `EstadisticaRepositorio` (`Repository<ContratoEntity, Long>`, sin save ni delete) usa SQL nativo portable entre MySQL y H2 con proyecciones por interfaz (`FilaConteo`, `FilaConteoEstado`, `FilaContratoFecha`): los alias de la consulta deben coincidir con los getters. El estado es el guardado en `contrato.estado`.
- Reporte SIRECI F5.2: `POST /api/reportes-sireci/{anio}/{mes}` genera (o regenera el último) y responde el periodo con `contratos` y `advertencias`; `GET /api/reportes-sireci` (periodos generados, el más reciente primero); `GET /api/reportes-sireci/{anio}/{mes}` (el periodo con sus `filas`); `GET /api/reportes-sireci/{anio}/{mes}/excel` (descarga `SIRECI-F5.2-AAAA-MM.xlsx`). Un periodo sin generar (o sin contratos) da 404. Generar: solo ADMIN; consultar y descargar: ADMIN y VICERRECTOR (un abogado no, porque trae todos los contratos). `GET/PUT /api/contratos/{id}/sireci` con `{"observacionesSireci", "vecesReportadoPrevias"}`.
- Suspensiones: `GET/POST /api/contratos/{id}/suspensiones` (la más reciente primero) y `PUT/DELETE /api/contratos/{id}/suspensiones/{suspensionId}` con `{"fechaInicio", "fechaFin", "motivo"}`; la respuesta trae `dias`, `estadoAnterior`, `vigente`, `registradaEn` y `registradaPor`. Leer: todos los roles; escribir: ADMIN y el abogado responsable. `GET /api/contratos/{id}` trae `suspensionVigente` (nulo si no hay). `TareaEstadosContrato` se apaga con `vri.contrato.tarea-estados.habilitada=false` (así en las pruebas, que llaman `ISuspensionServicio.sincronizarEstados(fecha)` e `IContratoServicio.actualizarEstadosPorFecha(fecha)`).
- Ordenadores del gasto: `GET /api/ordenadores-gasto?vigenteEn=AAAA-MM-DD&texto=&activo=` (`vigenteEn` para los selectores del contrato: periodos activos que cubren esa fecha; `texto` = nombre, cédula o cargo), `GET/PUT /api/ordenadores-gasto/{id}`, `POST /api/ordenadores-gasto`, `PATCH /{id}/cerrar` con `{"fechaHasta": ...}` y `PATCH /{id}/estado`.
- Catálogos: `GET /api/catalogos?activo=`, `GET/PUT /api/catalogos/{codigo}` (un código distinto en el cuerpo da 400), `POST /api/catalogos` y `PATCH /{codigo}/estado`. Ítems: `GET /api/catalogos/{codigo}/items?activo=true` (selectores), `GET/PUT /api/catalogos/{codigo}/items/{id}` (un ítem de otro catálogo da 404; un código distinto en el cuerpo da 400), `POST /api/catalogos/{codigo}/items` y `PATCH /{id}/estado`. Ya no existe `/api/catalogo-items`.
- Errores HTTP: 400 (validación o regla de negocio), 401 (sin token o token inválido), 403 (sin permiso), 404 (no existe), 409 (duplicado, o contrato suspendido con `GC-0013`), 415 (cuerpo que no es `application/json`).
- CORS (`configuracion/ConfiguracionCors`): `/api/**` acepta peticiones de los orígenes de `vri.cors.origenes-permitidos` (variable `CORS_ORIGENES`, por defecto `http://localhost:4200`, el `ng serve` del frontend; varios separados por coma). Métodos GET, POST, PUT, PATCH, DELETE y OPTIONS; encabezados `Content-Type`, `Authorization` y `Accept`; expone `Location`; sin credenciales (el token irá en `Authorization`, no en cookies). Otro origen recibe 403 en el preflight. La propiedad se repite en `src/test/resources/application.properties`.
- No hay borrado físico de maestros: se usa `PATCH /{id}/estado?activo=`.
- MySQL local: `docker compose up -d` (MySQL 8.4 en el puerto 3306, base `contratacion_vri`). Las pruebas usan H2 en memoria y no necesitan Docker.
- `src/test/resources/application.properties` reemplaza por completo al de `src/main`: toda propiedad que las pruebas necesiten (p. ej. `spring.jpa.defer-datasource-initialization`) hay que repetirla ahí. Las pruebas no cargan `data.sql` (`spring.sql.init.mode=never`); `CargaInicialTest` lo prueba en su propia base H2.
- Llaves asignadas a mano (`proyecto`, `consecutivo`): la entidad implementa `Persistable` para que crear haga INSERT y no merge (un merge sobrescribiría el registro existente).
- Lo que dependa de bloqueos o concurrencia se prueba también contra MySQL real: H2 no reproduce los bloqueos de InnoDB. Se puede correr una prueba apuntando a una base temporal con `-Dspring.datasource.url=jdbc:mysql://…/contratacion_vri_prueba` (y usuario/clave/driver de MySQL).

## Convenciones

- Código, comentarios y mensajes de error en español, con los nombres de tablas y campos de este documento.
- Las reglas de negocio viven en el backend; el frontend puede repetirlas para la experiencia de usuario, pero el backend es la fuente de verdad.
