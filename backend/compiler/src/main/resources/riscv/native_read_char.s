# Reads a line and returns its first character in a0.
.text
native_read_char:
    mv t6, ra
    jal native_read_line
    lw t0, 0(a0)
    bnez t0, native_read_char_1
    j native_error_input
native_read_char_1:
    addi t1, a0, 4
    lbu a0, 0(t1)
    li t0, 192
    bltu a0, t0, native_read_char_4
    # t2: bytes that follow the first one
    li t2, 1
    addi a0, a0, -192
    li t0, 32
    bltu a0, t0, native_read_char_3
    li t2, 2
    addi a0, a0, -32
    li t0, 16
    bltu a0, t0, native_read_char_3
    li t2, 3
    addi a0, a0, -16
native_read_char_3:
    addi t1, t1, 1
    lbu t3, 0(t1)
    addi t3, t3, -128
    slli a0, a0, 6
    add a0, a0, t3
    addi t2, t2, -1
    bnez t2, native_read_char_3
native_read_char_4:
    jr t6
