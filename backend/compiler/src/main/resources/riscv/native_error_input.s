.data
message_input: .asciz "\nError de ejecución: la entrada no tiene el tipo esperado o faltan datos\n"
.text
native_error_input:
    la a0, message_input
    j native_fail
