import type { ImportedFile } from '../model/types'

// Workspace shown the first time: the demos of the three languages (valid and with errors), the models that
// demo.pig imports, and y/demo-vivo.y, a short valid program to change while the editor validates it.
export const SAMPLE_FILES: readonly ImportedFile[] = [
  {
    path: 'y/demo.y',
    content: `%estructuras
estructura Direccion:
    cadena calle
    entero numero
estructura Persona:
    cadena nombre
    entero edad
    flotante promedio
    Direccion casa
    entero notas[3]
%funciones
definir promedio(entero a, entero b) -> flotante:
    flotante total = a + b
    retornar total / 2
definir clasificar({} Persona p) -> cadena:
    cadena r = ""
    si(p.edad >= 18) entonces
        si(p.promedio > 85.5) entonces
            cadena extra = " destacado"
            r = "adulto" + extra
        contrario
            r = "adulto"
    sino (p.edad >= 13) entonces
        r = "adolescente"
    contrario
        r = "nino"
    retornar r
definir sumar([] entero v, entero n) -> entero:
    entero suma = 0
    para(entero i = 0; i < n; i++):
        suma = suma + v[i]
    retornar suma
definir principal():
    Persona ana = {"Ana", 20, 90.5}
    ana.casa.numero = 42
    ana.notas[0] = 100
    entero datos[3] = {1, 2, 3}
    entero total = sumar(datos, 3)
    mientras(total > 0 && !(total == 3)) hacer
        total--
    cadena mensaje = "Ana es " + clasificar(ana)
    imprimir(mensaje, promedio(total, 4))
`,
  },
  {
    path: 'y/demo-errores.y',
    content: `%estructuras
estructura Punto:
    entero x
    entero y
%funciones
definir distancia({} Punto p) -> entero:
    entero d = p.x - p.y
    retornar d
definir principal():
    entero x = 10
    entero x = 20
    cadena nombre = 5
    x = "texto"
    contador = 3
    entero r = "a" * 2
    si(x) entonces
        imprimir("x no es bool")
    mientras(x + 1) hacer
        x--
    retornar distancia(p)
    entero s = sumar(1, 2, 3)
    entero t = sumar("uno", 2)
    Punto q = {1, 2, 3}
    Punto w = {"uno", 2}
    entero datos[3] = {1, 2, 3, 4}
    entero v[2] = {1, "dos"}
    cadena leido = leer(5)
    Punto lp = leer()
    romper
    continuar
    elegir(x):
        caso "uno":
            imprimir("uno")
definir sumar(entero a, entero b) -> entero:
    retornar "texto"
definir sinValor() -> entero:
    retornar
`,
  },
  {
    path: 'y/demo-vivo.y',
    content: `// Ejemplo para editar en vivo: cada cambio sugerido provoca un error distinto.
//  - sumar(p.x, p.y)      ->  sumar(1, 2, 3)        (cantidad de argumentos)
//  - sumar(p.x, p.y)      ->  sumar("uno", p.y)     (tipo de un argumento)
//  - retornar a + b       ->  retornar "texto"      (tipo de retorno)
//  - Punto p = {1, 2}     ->  Punto p = {1, 2, 3}   (inicializador de estructura)
//  - datos[3] = {1, 2, 3} ->  datos[2] = {1, 2, 3}  (tamaño del arreglo)
//  - agrega "romper" fuera del ciclo, o "caso "a":" en el elegir
%estructuras
estructura Punto:
    entero x
    entero y
%funciones
definir sumar(entero a, entero b) -> entero:
    retornar a + b
definir principal():
    Punto p = {1, 2}
    entero datos[3] = {1, 2, 3}
    entero total = sumar(p.x, p.y)
    para(entero i = 0; i < 3; i++):
        total = total + datos[i]
    elegir(total):
        caso 9:
            imprimir("nueve")
        siempre:
            imprimir("total: ", total)
`,
  },
  {
    path: 'escuela/base/Ser.z',
    content: `package escuela.base;

public class Ser {
  protected boolean activo;

  public Ser() {
    activo = true;
  }

  public String toString() {
    return "ser";
  }
}
`,
  },
  {
    path: 'escuela/modelos/Estudiante.z',
    content: `package escuela.modelos;
import escuela.base.Ser;

public class Estudiante extends Ser {
  private String nombre;
  private int edad;
  protected double[] notas;
  int creditos;

  public Estudiante(String nombre, int edad) {
    super();
    this.nombre = nombre;
    this.edad = edad;
    notas = new double[3];
    creditos = 0;
  }

  public Estudiante() {
    this("Anonimo", 0);
  }

  public double promedio() {
    double suma = 0.0;
    for (int i = 0; i < 3; i++) {
      suma += notas[i];
    }
    return suma / 3;
  }

  public String clasificar() {
    double p = promedio();
    if (p >= 90.0) {
      return "excelente";
    } else if (p >= 61) {
      return "aprobado";
    } else {
      return "reprobado";
    }
  }

  @Override
  public String toString() {
    String estado = edad >= 18 ? "adulto" : "menor";
    return nombre + " (" + estado + ")";
  }

  public void inscribir(int cursos) {
    int restantes = cursos;
    while (restantes > 0) {
      creditos += 5;
      restantes--;
    }
    switch (creditos) {
      case 0: println("sin cursos"); break;
      default: println("creditos: " + creditos);
    }
    int nota = (int) promedio();
    Estudiante otro = new Estudiante("Luis", 20);
    print(otro.clasificar(), nota);
  }
}
`,
  },
  {
    path: 'Cuenta.z',
    content: `public class Cuenta {
  private int saldo;
  private int saldo;
  public void depositar(int monto) {
    String texto = monto;
    saldo = "cien";
    total = 5;
    boolean b = true + 1;
    if (saldo) {
      println("hay saldo");
    }
    while (monto - 1) {
      monto--;
    }
    this.retirar(monto);
  }
  public Cuenta(int inicial) {
    saldo = inicial;
  }
  public int consultar(int mes) {
    return "sin datos";
  }
  public void cerrar() {
    Cuenta otra = new Cuenta("cero");
    this.depositar("cien");
    int a = consultar(1, 2);
    int b = consultar("enero");
    Cuenta leida = readln();
    switch (saldo) {
      case "uno": continue;
    }
    break;
    return 1;
  }
  public int vacio() {
    return;
  }
}
`,
  },
  {
    path: 'demo.pig',
    content: `import modelos.Persona.z
import modelos.Profesor.z
import modelos.tipos.y
VARIABILES>
esto edad : numerus 20;
esto activo : bool verum;
esto total : numerus edad * 2;
esto g : decimalis 9.81;
esto inicial : littera 'a';
esto saludo : "Hola";
series notas[3] : numerus {90, 85, 70};
esto casa : Direccion {"Calle 5", 42};
esto ana : novus Persona("Ana", 30);
esto profe : novus Profesor("Luis", 45, "Mate") : Persona;
esto nadie : null : Persona;
MAIOR>
>> saludo >> ana.getNombre();
edad <<;
si (edad >= 18 && activo) {
    total = doble(edad);
} aliter (edad > 12) {
    total = edad + 1;
} aliter {
    total = 0;
}
per (esto i : numerus 0; i < 3; i++) {
    total = total + notas[i];
}
dum (total > 100) {
    total = total - 10;
    si (total == 50) { interrumpe; }
}
facere {
    g = g * 2;
} dum (g < 100.0);
casa.numero = profe.getEdad();
FINIS;
`,
  },
  {
    path: 'demo-errores.pig',
    content: `import modelos.Persona.z
import modelos.NoExiste.z
import modelos.tipos.y
VARIABILES>
esto edad : numerus 20;
esto edad : numerus 30;
esto nombre : textum 15;
esto ana : novus Persona("Ana", 30);
esto casa : Direccion {"Calle 5", 42, 7};
esto otra : Direccion {5, 42};
series notas[2] : numerus {90, 85, 70};
esto beto : novus Persona(30);
MAIOR>
edad = "veinte";
contador = 1;
edad = edad * verum;
si (edad) { edad = 1; }
dum (edad + 1) { interrumpe; }
>> ana.getApellido();
edad = doble(1, 2);
edad = doble("dos");
>> ana.getNombre(1);
ana <<;
interrumpe;
perge;
FINIS;
`,
  },
  {
    path: 'modelos/Persona.z',
    content: `package modelos;

public class Persona {
  private String nombre;
  private int edad;

  public Persona(String nombre, int edad) {
    this.nombre = nombre;
    this.edad = edad;
  }

  public String getNombre() {
    return nombre;
  }

  public int getEdad() {
    return edad;
  }
}
`,
  },
  {
    path: 'modelos/Profesor.z',
    content: `package modelos;
import modelos.Persona;

public class Profesor extends Persona {
  private String curso;

  public Profesor(String nombre, int edad, String curso) {
    super(nombre, edad);
    this.curso = curso;
  }

  public String getCurso() {
    return curso;
  }
}
`,
  },
  {
    path: 'modelos/tipos.y',
    content: `%estructuras
estructura Direccion:
    cadena calle
    entero numero
%funciones
definir doble(entero x) -> entero:
    retornar x * 2
`,
  },
]
