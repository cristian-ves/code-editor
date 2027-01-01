.text
native_print_char:
    mv t5, ra
    jal native_encode_char
    mv a3, a0
    mv a4, a1
native_print_char_1:
    andi a0, a3, 255
    jal native_put
    srli a3, a3, 8
    addi a4, a4, -1
    bnez a4, native_print_char_1
    jr t5
