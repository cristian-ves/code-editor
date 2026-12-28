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
definir fueraDeRango() -> entero:
    entero notas[3] = {1, 2, 3}
    retornar notas[5]
definir sinRetorno(entero a) -> entero:
    si(a > 0) entonces
        retornar a
definir inalcanzable():
    mientras(verdadero) hacer
        romper
        romper
