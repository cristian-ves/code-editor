# a0: index, a1: size of the array.
.data
message_index_1: .asciz "\nError de ejecución: índice "
message_index_2: .asciz " fuera de rango; el arreglo tiene tamaño "
message_index_3: .asciz "\n"
.text
native_error_index:
    mv s6, a0
    mv s7, a1
    la a0, message_index_1
    jal native_error_index_1
    mv a0, s6
    jal native_print_int
    la a0, message_index_2
    jal native_error_index_1
    mv a0, s7
    jal native_print_int
    la a0, message_index_3
    j native_fail
# Prints a text that ends in 0.
native_error_index_1:
    mv s8, ra
    mv s5, a0
native_error_index_2:
    lbu a0, 0(s5)
    beqz a0, native_error_index_3
    jal native_put
    addi s5, s5, 1
    j native_error_index_2
native_error_index_3:
    jr s8
