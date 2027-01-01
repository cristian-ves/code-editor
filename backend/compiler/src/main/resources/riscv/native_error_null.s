.data
message_null: .asciz "\nError de ejecución: se usó un valor null\n"
.text
native_error_null:
    la a0, message_null
    j native_fail
