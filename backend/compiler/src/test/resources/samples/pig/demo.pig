import modelos.Persona.z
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
