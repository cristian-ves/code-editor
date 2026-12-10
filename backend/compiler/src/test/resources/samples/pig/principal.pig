import carpeta.Objeto1.z
import carpeta.Funciones.y
VARIABILES>
esto edad : numerus 20;
esto cifrado : bool falsus;
esto total : numerus edad * 2;
esto g : decimalis 9.81;
esto i : littera 'a';
series e[2] : numerus {1, 1};
series e_[2] : textum;
series r[3] : Persona;
esto dir : Direccion {"Calle", 42};
esto c : Persona {"V", 25, {"Av", 500}};
esto c2 : Persona { o.getNombre(), 12, dir };
esto o : novus Persona(12, "P");
esto o2 : novus Profesor(12, o, novus Persona()) : Persona ;
esto nulo : null : Persona ;
MAIOR>
>> "Hola" >> edad ;
edad <<;
<<;
si (edad >= 18) { cifrado = verum || 1 == 1; } aliter (edad > 10) { } aliter { }
dum (edad < 100) { edad = edad + 1; perge; }
facere { interrumpe; } dum (edad < 10);
per (esto k : numerus 0; k < 10; k++) { }
r[2].hablar(o.getNombre());
s = o.apellidos[0].getNombre();
FINIS;
