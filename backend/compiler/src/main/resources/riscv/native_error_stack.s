.data
message_stack: .asciz "\nError de ejecución: se agotó el stack (demasiadas llamadas anidadas)\n"
.text
native_error_stack:
    la a0, message_stack
    j native_fail
