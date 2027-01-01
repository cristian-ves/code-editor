.data
message_heap: .asciz "\nError de ejecución: se agotó el heap\n"
.text
native_error_heap:
    la a0, message_heap
    j native_fail
