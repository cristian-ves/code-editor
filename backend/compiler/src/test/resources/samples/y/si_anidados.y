%funciones
definir clasificar(entero edad) -> cadena:
    cadena r = ""
    si(edad >= 18) entonces
        si(edad >= 65) entonces
            r = "jubilado"
        sino (edad >= 30) entonces
            r = "adulto"
        contrario
            r = "joven"
    sino (edad >= 13) entonces
        si(edad == 17) entonces
            r = "casi adulto"
        contrario
            r = "adolescente"
    contrario
        r = "nino"
    retornar r
