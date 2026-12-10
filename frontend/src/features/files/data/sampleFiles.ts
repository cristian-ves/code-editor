import type { ImportedFile } from '../model/types'

// Workspace shown the first time, so the explorer has something to work with.
export const SAMPLE_FILES: readonly ImportedFile[] = [
  {
    path: 'principal.pig',
    content: 'import modelos.Persona.z\nimport modelos.tipos.y\nVARIABILES>\nesto edad : numerus 20;\n',
  },
  {
    path: 'demo.y',
    content: '%estructuras\nestructura Punto:\n    entero x\n    entero y\n',
  },
  {
    path: 'modelos/Persona.z',
    content: 'public class Persona {\n  private String nombre;\n  private int edad;\n}\n',
  },
  {
    path: 'modelos/tipos.y',
    content: '%estructuras\nestructura Direccion:\n    cadena calle\n    entero numero\n',
  },
]
