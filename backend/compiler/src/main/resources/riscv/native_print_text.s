# Prints a1 bytes from a0.
.text
native_print_text:
    mv t5, ra
    mv a3, a0
    add a4, a0, a1
native_print_text_1:
    bgeu a3, a4, native_print_text_2
    lbu a0, 0(a3)
    jal native_put
    addi a3, a3, 1
    j native_print_text_1
native_print_text_2:
    jr t5
