%funciones
definir calcular(entero a, entero b) -> entero:
    entero total = (a * 2 +
                    b * 3 -
        1)
    entero datos[3] = {a,
                       b,
                       total}
    si((a > 0 &&
        b > 0) ||
       total == 0) entonces
        imprimir("positivos: ",
                 total)
    retornar total
