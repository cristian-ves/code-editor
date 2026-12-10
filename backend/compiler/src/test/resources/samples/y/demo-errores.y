%estructuras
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
