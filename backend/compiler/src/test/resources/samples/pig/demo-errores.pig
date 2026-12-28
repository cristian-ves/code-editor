import modelos.Persona.z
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
edad = notas[5];
dum (edad > 0) { interrumpe; interrumpe; }
FINIS;
