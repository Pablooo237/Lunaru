# Guía rápida de Caja

**Para qué sirve:** cerrar el día comparando el efectivo que debería haber en el cajón con el que se contó realmente.

> Solo cuenta el **efectivo**. Transferencias, tarjeta y De Una se muestran como referencia y no entran en el arqueo.

**Fórmulas**

```
Debería haber = fondo inicial + ingresos en efectivo − egresos en efectivo
Diferencia    = efectivo contado − debería haber
```

---

## Antes de empezar (una sola vez)

1. Ir a **Más (☰) → Opciones → Pagos**.
2. Verificar que el método **Efectivo** tenga la **estrella** (badge **EFECTIVO**).
3. Dejar con estrella **solo los métodos que realmente dejan billetes/monedas en el cajón**.

Si ningún método tiene estrella, la pantalla de Caja muestra un aviso en rojo y el arqueo no calcula bien.

---

## Cerrar el día, paso a paso

1. Ir a **Más (☰) → Caja**.
2. Elegir la vista **Día** y navegar a la fecha con las flechas **← →** o tocando el título para abrir el calendario.
3. Revisar la tarjeta grande **"DEBERÍA HABER EN CAJA · EFECTIVO"**: ese es el monto que tiene que haber en el cajón.
4. En **"Conteo de caja"**, escribir el **Fondo inicial**: con cuánto efectivo abrió la caja ese día (si no hubo, dejar `0`).
5. Contar físicamente el efectivo y escribirlo en **"Efectivo contado"**.
6. Leer la tarjeta de resultado:
   - **"La caja cuadra"** → coincide.
   - **"Sobra $X"** → hay más de lo esperado.
   - **"Falta $X"** → hay menos de lo esperado.
7. Si hay una diferencia, explicarla en **"Notas del cierre"** (ej.: "faltó un vuelto", "se dejó cambio").
8. Tocar **"Cerrar caja del día"** y confirmar en el diálogo (**Esperado / Contado / Resultado**).

Listo: el día queda **Cerrado · Cuadra** o **Cerrado · Diferencia**.

> **Ejemplo:** fondo $500 + ingresos en efectivo $1.200 − egresos en efectivo $150 = **debería haber $1.550**. Si se contaron $1.540, la app muestra **"Falta $10"**.

---

## Cómo leer la pantalla

| Elemento | Qué significa |
|---|---|
| **Debería haber en caja · efectivo** | Efectivo que debería estar en el cajón. Es el número contra el que se compara el conteo. |
| **Ingresos / Egresos / Neto total** | Movimientos del día con **todos** los métodos. Solo referencia. |
| **Fondo inicial** | Efectivo con el que se abrió la caja. Se escribe a mano. |
| **Efectivo contado** | Lo que se contó físicamente al cerrar. |
| **Diferencia** | `contado − esperado`. Positivo = sobra, negativo = falta, cero = cuadra. |
| **Desglose por método de pago** | Cuántos movimientos y cuánto entró/salió por cada método. El badge **EFECTIVO** marca los que suman al arqueo. |
| **Movimientos del día** | Detalle de cada ingreso/gasto con hora y método. |
| **Cierre guardado** | Foto del día al momento de cerrar: fondo, efectivo, esperado, contado, diferencia y notas. |

### Estados (chips)

| Chip | Significado |
|---|---|
| **Cerrado · Cuadra** | Hay cierre y la diferencia es $0. |
| **Cerrado · Diferencia** | Hay cierre, pero sobra o falta efectivo. |
| **Desactualizado** | Se agregó o borró un movimiento después de cerrar. Hay que reabrir y volver a cerrar. |
| **Pendiente** | Es hoy, hay movimientos y todavía no se cerró. |
| **Sin cierre** | Día pasado con movimientos y sin cierre. |
| **Sin movimientos** | No hubo ingresos ni gastos. |
| **Futuro** | No se puede cerrar todavía. |

---

## Reglas de oro

- **Un cierre por día.** Si el día ya está cerrado, primero hay que reabrirlo.
- **Reabrir borra el conteo y las notas** de ese cierre. El diálogo lo advierte.
- **No se puede cerrar un día futuro.**
- El cierre guarda una **foto congelada**: si después se edita el historial, el cierre queda **Desactualizado** hasta reabrirlo.
- En modo **administrador (revisión)** la pantalla es **solo lectura**: se puede consultar, pero no cerrar ni reabrir.
- En **Semana** y **Mes** no se cierra nada: son consolidados para controlar. El cierre siempre es por día.

---

## Revisar la semana y el mes

- **Semana:** lunes a domingo. Muestra totales, cierres (`X/7`), días **faltantes** y **diferencias**. Tocar un día abre su cierre.
- **Mes:** resumen, calendario por colores, **diferencia acumulada** y listas de **días sin cierre**, **cierres con diferencia** y **cierres desactualizados**.
  - Verde: cuadra.
  - Rojo: diferencia o falta de cierre.
  - Azul: desactualizado.
  - Gris: sin movimientos.

---

## Qué hacer si…

| Situación | Acción |
|---|---|
| **Falta o sobra efectivo** | Escribir el motivo en las notas y cerrar igual. La diferencia queda registrada. |
| **Me equivoqué en el conteo** | Abrir el día → **"Reabrir cierre"** → volver a contar y cerrar. |
| **Olvidé cerrar un día anterior** | Ir a esa fecha, completar fondo y conteo, y cerrar. |
| **Aparece "Desactualizado"** | Reabrir el cierre y volver a cerrar con los movimientos corregidos. |
| **No aparece el botón de cerrar** | Puede ser un día futuro, un día ya cerrado o estar en modo revisión (admin). |
| **El esperado da $0 o raro** | Revisar que **Efectivo** tenga la estrella en **Opciones → Pagos**. |

---

## Guion corto para capacitar (2 minutos)

> "La app calcula cuánto efectivo debería haber en la caja: el fondo con el que abrimos, más lo que entró en efectivo, menos lo que salió en efectivo. Nosotros contamos el efectivo real y lo escribimos. Si coincide, la caja cuadra; si hay más, sobra; si hay menos, falta. Si hay diferencia, la explicamos en las notas y cerramos. Al cerrar queda guardada una foto del día. Si después se agrega o borra un movimiento, el cierre aparece como desactualizado y hay que reabrirlo y volver a cerrar. La semana y el mes sirven para revisar qué días faltan cerrar o tienen diferencias, pero el cierre siempre se hace día por día. Lo importante: solo el efectivo cuenta; los demás métodos son solo referencia."
