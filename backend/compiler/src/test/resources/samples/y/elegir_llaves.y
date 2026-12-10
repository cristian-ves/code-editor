%funciones
definir evaluar(entero opcion, entero total) -> entero:
    elegir(opcion) {
        caso 1:
            si(total > 100) entonces
                total = total - 10
            contrario
                total = total + 1
            romper
        caso 2:
            para(entero i = 0; i < 3; i++):
                total++
            romper
        siempre:
            total = 0
    }
    retornar total
