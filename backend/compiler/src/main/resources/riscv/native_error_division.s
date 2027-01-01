.data
message_division: .asciz "\nError de ejecución: división entre cero\n"
.text
native_error_division:
    la a0, message_division
    j native_fail
