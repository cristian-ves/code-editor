# Manual de usuario

Contacto Alien permite escribir, revisar y ejecutar programas con tres lenguajes:

| Lenguaje | Archivo | Para qué sirve |
|---|---|---|
| Y | `.y` | Funciones y estructuras |
| Zetariano | `.z` | Clases |
| Pig Latin | `.pig` | Programa principal, el único que se ejecuta |

## 1. Abrir la aplicación

1. Inicia la API: `java -jar api/target/api.jar`, dentro de `backend` (ver el manual técnico).
2. Inicia la interfaz: `npm run dev`, dentro de `frontend`.
3. Abre `http://localhost:5173`.

La primera vez aparecen archivos de ejemplo.

## 2. La pantalla

| Zona | Qué contiene |
|---|---|
| Barra superior | Archivo seleccionado, **Guardar**, **Guardar todo** y **Ejecutar** |
| Explorador (izquierda) | Carpetas y archivos del proyecto |
| Editor (centro) | El código, con colores y errores marcados mientras escribes |
| Resultados (abajo) | Árbol, tablas, cuartetas, código, consola y errores |
| Barra inferior | Cantidad de archivos, errores y cambios sin guardar |

## 3. Trabajar con archivos

- **Crear:** usa los botones del explorador. El archivo nuevo queda en la carpeta seleccionada.
- **Renombrar, mover, descargar o eliminar:** clic derecho sobre el archivo o la carpeta. También puedes usar F2 y Supr.
- **Abrir desde el disco:** el botón de subir permite elegir archivos, una carpeta o un `.zip`. Una carpeta o un `.zip` reemplaza el proyecto actual; la aplicación pregunta antes.
- **Descargar el proyecto:** el botón de descarga crea un `.zip` con todo, incluidas las carpetas vacías.

La descarga usa lo que ves en el editor. Si hay cambios sin guardar, el aviso lo indica.

### Guardar

| Acción | Botón | Teclado |
|---|---|---|
| Guardar el archivo seleccionado | **Guardar** | Ctrl+S |
| Guardar todos los cambios | **Guardar todo** | Ctrl+Mayús+S |

Los botones se activan cuando hay cambios. Un punto naranja junto al nombre indica que falta guardar.

El proyecto se guarda en este navegador. Descárgalo para usarlo en otro equipo.

## 4. Ejecutar un programa

1. Selecciona un archivo `.pig`.
2. Presiona **Ejecutar** o Ctrl+Enter.
3. Lee la salida en la pestaña **Consola**.

Si hay errores, se abre la pestaña **Errores**. Haz clic en uno para ir a su línea.

Un `.y` o un `.z` también se puede analizar, pero no se ejecuta: impórtalo desde un `.pig`.

### Elegir C o RISC-V

En la consola, **Ejecutar en** tiene dos opciones:

- **C:** el programa se compila con gcc. Es la opción más rápida.
- **RISC-V:** el programa corre en el simulador RARS. La primera salida tarda cerca de medio segundo.

Elige una y presiona **Ejecutar de nuevo**. El botón **Ejecutar** también usa esa opción. El mensaje final indica dónde se ejecutó.

### Datos de entrada

Si el programa lee datos (`<<`), escríbelos en **Entrada** antes de ejecutar: un dato por línea y en orden. Después presiona **Ejecutar de nuevo**.

### Descargar el código generado

- Pestaña **Código C**: botón **Descargar .c**.
- Pestaña **RISC-V**: botón **Descargar .s**.

El `.s` se abre en RARS. Activa *Settings → Initialize Program Counter to global 'main' if defined* antes de ensamblar. También puedes ejecutarlo así:

```bash
java -jar rars1_6.jar nc sm programa.s
```

## 5. Las pestañas de resultados

| Pestaña | Qué muestra |
|---|---|
| Árbol | Árbol de sintaxis abstracta |
| Tabla de símbolos | Nombres declarados, con tipo, ámbito y posición |
| Tabla de tipos | Tipos básicos, estructuras y clases |
| Cuartetas | Código intermedio |
| Código C | El programa en C |
| RISC-V | El programa en ensamblador |
| Consola | Salida, entrada y destino de ejecución |
| Errores | Errores léxicos, sintácticos y semánticos |

## 6. Ejemplo completo

El proyecto tiene cuatro archivos:

```
principal.pig
figuras/Figura.z
figuras/Circulo.z
utiles/calculos.y
```

**`principal.pig`**

```
import figuras.Figura.z
import figuras.Circulo.z
import utiles.calculos.y

VARIABILES>
esto nombre : textum "";
esto lado : numerus 0;
esto base : novus Figura("cuadrado", 0.0);
esto redonda : novus Circulo(2.0) : Figura;
series medidas[3] : numerus {4, 8, 15};

MAIOR>
>> "¿Cómo te llamas?";
nombre <<;
>> "Lado del cuadrado:";
lado <<;
base.cambiarArea(lado * lado);
>> "Hola, " + nombre;
>> base.describir();
>> redonda.describir();
>> "Factorial de " + lado + ": " + factorial(lado);
>> "Suma: " >> sumar(medidas, 3);
per (esto i : numerus 0; i < 3; i++) {
    si (medidas[i] % 2 != 0) {
        >> "Medida impar: " >> medidas[i];
    }
}
FINIS;
```

**`figuras/Figura.z`**

```java
package figuras;

public class Figura {
    protected String nombre;
    protected double area = 0.0;

    public Figura(String nombre, double area) {
        this.nombre = nombre;
        this.area = area;
    }

    public void cambiarArea(double nueva) {
        area = nueva;
    }

    public double calcularArea() {
        return area;
    }

    public String describir() {
        return nombre + " con area " + calcularArea();
    }
}
```

**`figuras/Circulo.z`**

```java
package figuras;

public class Circulo extends Figura {
    private double radio;

    public Circulo(double radio) {
        super("circulo", 0.0);
        this.radio = radio;
    }

    @Override
    public double calcularArea() {
        return 3.1416 * radio * radio;
    }
}
```

**`utiles/calculos.y`**

```
%funciones
definir factorial(entero n) -> entero:
    si(n <= 1) entonces
        retornar 1
    retornar n * factorial(n - 1)

definir sumar([] entero valores, entero cantidad) -> entero:
    entero total = 0
    para(entero i = 0; i < cantidad; i++):
        total = total + valores[i]
    retornar total
```

Con la entrada `Marta` y `5` (una por línea), la salida es igual en C y en RISC-V:

```
¿Cómo te llamas?
Lado del cuadrado:
Hola, Marta
cuadrado con area 25.0
circulo con area 12.5664
Factorial de 5: 120
Suma: 27
Medida impar: 15
```

`redonda` se declara como `Figura`, pero es un `Circulo`. Por eso `describir()` usa el área del círculo.

## 7. Guía rápida de los lenguajes

| Para | Y | Zetariano | Pig Latin |
|---|---|---|---|
| Variable | `entero a = 1` | `int a = 1;` | `esto a : numerus 1;` |
| Arreglo | `entero v[3]` | `int[] v = new int[3];` | `series v[3] : numerus;` |
| Condición | `si(a > 1) entonces` | `if (a > 1) { }` | `si (a > 1) { }` |
| Si no | `contrario` | `else { }` | `aliter { }` |
| Mientras | `mientras(a > 0) hacer` | `while (a > 0) { }` | `dum (a > 0) { }` |
| Para | `para(entero i = 0; i < 3; i++):` | `for (int i = 0; i < 3; i++) { }` | `per (esto i : numerus 0; i < 3; i++) { }` |
| Salir del ciclo | `romper` | `break;` | `interrumpe;` |
| Siguiente vuelta | `continuar` | `continue;` | `perge;` |
| Imprimir | `imprimir(a)` | `println(a);` | `>> a;` |
| Leer | `a = leer()` | `a = readln();` | `a <<;` |

Reglas que conviene recordar:

- En Y, la sangría forma los bloques.
- En Pig Latin, las variables van en `VARIABILES>` y las instrucciones en `MAIOR>`. El programa termina con `FINIS;`.
- Las rutas de `import` empiezan en la raíz del proyecto: `import figuras.Figura.z`.
- Un `.z` dentro de una carpeta debe declarar su `package` y llamarse como su clase.
- Desde Pig Latin solo se usan miembros `public`.

## 8. Mensajes frecuentes

| Mensaje | Qué hacer |
|---|---|
| No se pudo conectar con el servidor del compilador | Inicia la API |
| El archivo importado '…' tiene errores | Corrige ese archivo; sus errores aparecen en la misma lista |
| Este archivo es una biblioteca | Ejecuta un `.pig` que lo importe |
| La entrada no tiene el tipo esperado o faltan datos | Revisa los datos de **Entrada** |
| Índice … fuera de rango | El programa usó una posición que el arreglo no tiene |
| Se usó un valor null | El programa usó un objeto que no se creó |
| El programa tardó más de … segundos | Revisa los ciclos. En RISC-V, prueba también en C |
| Se agotó el heap | El programa reserva demasiada memoria |
