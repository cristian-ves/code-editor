%estructuras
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
