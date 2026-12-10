%estructuras
estructura Persona:
    entero edad
    cadena nombre
    flotante promedio
    caracter letra
    entero miArray[10]
    MiEstructura m
%funciones
definir f(entero a, [] entero v, {} Persona p) -> entero:
    entero n[5] = {10, 20}
    entero mat[3][3]
    bool b = verdadero
    n[2] = n[0] * 3
    Persona p1 = {1, "a"}
    p1.nombre = "Y"
    si(a > 18) entonces
        imprimir("m")
    sino (a == 18) entonces
        a++
    contrario
        a--
    elegir(a):
        caso 1:
            a = 10
            romper
        siempre:
            romper
    para(entero i = 0; i < 10; i++):
        continuar
    mientras(a < 5) hacer
        a++
    hacer:
        a++
    mientras(a < 10)
    cadena x = leer()
    retornar 160
