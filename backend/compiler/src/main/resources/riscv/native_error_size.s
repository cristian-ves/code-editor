.data
message_size: .asciz "\nError de ejecución: tamaño de arreglo negativo o distinto del esperado\n"
.text
native_error_size:
    la a0, message_size
    j native_fail
